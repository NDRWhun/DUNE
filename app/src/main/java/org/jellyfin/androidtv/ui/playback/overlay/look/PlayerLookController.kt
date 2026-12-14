package org.jellyfin.androidtv.ui.playback.overlay.look

import android.content.Context
import android.view.KeyEvent
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.UserSettingPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.preference.constant.ZoomMode
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.toLookItem
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.PlaybackControllerContainer
import org.jellyfin.androidtv.ui.playback.VideoQualityController
import org.jellyfin.androidtv.ui.playback.VideoSpeedController
import org.jellyfin.androidtv.ui.playback.audioTrackLabel
import org.jellyfin.androidtv.ui.playback.overlay.trickplayTile
import org.jellyfin.androidtv.ui.playback.setSubtitleIndex
import org.jellyfin.androidtv.util.coil.SubsetTransformation
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.trickPlayApi
import org.jellyfin.sdk.api.client.util.AuthorizationHeaderBuilder
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.request.GetEpisodesRequest
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber
import java.util.UUID

/**
 * What the player screen does for the controls of a look. CustomPlaybackOverlayFragment implements it.
 */
interface PlayerLookHost {
	fun closePlayer()

	/**
	 * Handles a key while the skip prompt (skip intro and the like) shows, like the original controls do: OK skips and
	 * Back hides the prompt. Returns false when the prompt doesn't show or the key isn't for it.
	 */
	fun handleSkipPromptKey(keyCode: Int): Boolean

	/**
	 * The controls or one of their panels opened (true) or closed (false). The skip prompt only shows without them.
	 */
	fun onControlsVisibilityChanged(visible: Boolean)

	/**
	 * Plays another episode of the season, from the Episodes panel.
	 */
	fun playEpisode(id: UUID)
}

/**
 * The controls of the video player in the Ember, Lumina and Nocturne looks, between the player screen and their
 * Compose layer: it keeps what the controls show in [media] and [controls], and passes their buttons on to the
 * PlaybackController.
 *
 * The player screen tells it when something changes ([onProgress], [onPlayStateChanged], [onItemChanged]), and the
 * Compose layer gives it every key first ([onKeyEvent]), so it handles the keys the original controls handle without
 * a button: skipping with Left and Right while the controls are hidden, OK to pause, the media keys and Back.
 */
class PlayerLookController(
	val style: HomeStyle,
	private val owner: LifecycleOwner,
	private val host: PlayerLookHost,
) : KoinComponent {
	private val playbackControllerContainer: PlaybackControllerContainer by inject()
	private val userPreferences: UserPreferences by inject()
	private val userSettingPreferences: UserSettingPreferences by inject()
	private val api: ApiClient by inject()
	private val imageLoader: ImageLoader by inject()
	private val context: Context by inject()

	private val playbackController: PlaybackController?
		get() = playbackControllerContainer.playbackController

	private val _media = MutableStateFlow(PlayerMedia())
	val media: StateFlow<PlayerMedia> = _media.asStateFlow()

	private val _controls = MutableStateFlow(PlayerControlsState())
	val controls: StateFlow<PlayerControlsState> = _controls.asStateFlow()

	private val _tracks = MutableStateFlow(PlayerTracks())
	val tracks: StateFlow<PlayerTracks> = _tracks.asStateFlow()

	private val _settings = MutableStateFlow(PlayerSettings())
	val settings: StateFlow<PlayerSettings> = _settings.asStateFlow()

	private val _episodes = MutableStateFlow<List<LookItem>?>(null)

	/**
	 * The episodes of the season that plays, null while they load.
	 */
	val episodes: StateFlow<List<LookItem>?> = _episodes.asStateFlow()
	private var episodesSeason: UUID? = null
	private var episodesJob: Job? = null

	private val _thumbnail = MutableStateFlow<PlayerThumbnail?>(null)
	val thumbnail: StateFlow<PlayerThumbnail?> = _thumbnail.asStateFlow()
	private var thumbnailRequest: Disposable? = null

	private var seekJob: Job? = null

	// Made when first used: making them sets the speed and reads the quality setting
	private var speedController: VideoSpeedController? = null
	private var qualityController: VideoQualityController? = null

	/**
	 * Keys whose press was handled here: their release is handled here too, so it doesn't reach a button.
	 */
	private val handledKeys = mutableSetOf<Int>()
	private var overlayShown = false

	val skipForwardMs: Long
		get() = userSettingPreferences[userSettingPreferences.skipForwardLength].toLong()

	val skipBackMs: Long
		get() = userSettingPreferences[userSettingPreferences.skipBackLength].toLong()

	/**
	 * How long the controls stay after the last key press while the video plays.
	 */
	val hideDelayMs: Long
		get() = userPreferences[UserPreferences.playerControlsHideDuration].toLong()

	// Updates from the player screen

	fun onProgress() {
		val controller = playbackController ?: return
		_media.update {
			it.copy(
				positionMs = controller.currentPosition,
				durationMs = controller.duration,
				bufferedMs = controller.bufferedPosition,
				playing = controller.isPlaying,
				paused = controller.isPaused,
			)
		}
	}

	fun onPlayStateChanged() = onProgress()

	fun onItemChanged() {
		val controller = playbackController ?: return
		val item = controller.currentlyPlayingItem ?: return
		val isEpisode = item.type == BaseItemKind.EPISODE
		val seriesName = item.seriesName?.takeIf { it.isNotBlank() }
		val previous = _media.value

		_media.value = previous.copy(
			itemId = item.id,
			title = if (isEpisode && seriesName != null) seriesName else item.name.orEmpty(),
			seriesName = seriesName,
			episodeName = if (isEpisode) item.name?.takeIf { it.isNotBlank() } else null,
			seasonNumber = if (isEpisode) item.parentIndexNumber else null,
			episodeNumber = if (isEpisode) item.indexNumber else null,
			overview = item.overview?.takeIf { it.isNotBlank() },
			isEpisode = isEpisode,
			seriesId = item.seriesId,
			seasonId = item.seasonId,
			canSeek = controller.canSeek(),
			hasNext = controller.hasNextItem(),
			hasPrevious = controller.hasPreviousItem(),
		)
		onProgress()

		// Another episode or movie: the panels and the seek bar start over
		if (previous.itemId != null && previous.itemId != item.id) {
			cancelScrub()
			_controls.update { it.copy(panel = null, pausedInfo = false) }
			notifyOverlay()
		}
	}

	// Showing and hiding

	fun showControls() {
		_controls.update {
			if (it.visible) it.copy(interaction = it.interaction + 1, pausedInfo = false)
			else it.copy(visible = true, pausedInfo = false, opened = it.opened + 1, interaction = it.interaction + 1)
		}
		notifyOverlay()
	}

	fun hideControls() {
		commitScrub()
		_controls.update { it.copy(visible = false, panel = null) }
		notifyOverlay()
	}

	/**
	 * Restarts the time the controls hide after.
	 */
	fun interact() {
		_controls.update { it.copy(interaction = it.interaction + 1) }
	}

	fun openPanel(panel: PlayerPanel) {
		when (panel) {
			PlayerPanel.AUDIO_SUBTITLES -> readTracks()
			PlayerPanel.SETTINGS, PlayerPanel.SPEED -> readSettings()
			PlayerPanel.EPISODES -> loadEpisodes()
		}
		commitScrub()
		_controls.update { it.copy(visible = true, panel = panel, pausedInfo = false) }
		notifyOverlay()
	}

	fun closePanel() {
		_controls.update { it.copy(panel = null, interaction = it.interaction + 1) }
		notifyOverlay()
	}

	/**
	 * Shows what plays over the paused video, in the Ember look.
	 */
	fun showPausedInfo() {
		_controls.update { if (it.visible || it.panel != null) it else it.copy(pausedInfo = true) }
	}

	private fun notifyOverlay() {
		val state = _controls.value
		val shown = state.visible || state.panel != null
		if (shown != overlayShown) {
			overlayShown = shown
			host.onControlsVisibilityChanged(shown)
		}
	}

	// Buttons

	fun playPause() {
		playbackController?.playPause()
		interact()
	}

	fun restart() {
		val controller = playbackController ?: return
		if (!controller.canSeek()) return
		cancelScrub()
		controller.seek(0)
		_media.update { it.copy(positionMs = 0) }
		interact()
	}

	fun skipBack() {
		val controller = playbackController ?: return
		if (!controller.canSeek()) return
		cancelScrub()
		controller.rewind()
		interact()
	}

	fun skipForward() {
		val controller = playbackController ?: return
		if (!controller.canSeek()) return
		cancelScrub()
		controller.fastForward()
		interact()
	}

	fun playNext() {
		val controller = playbackController ?: return
		if (controller.hasNextItem()) controller.next()
	}

	fun playEpisode(id: UUID) {
		_controls.update { it.copy(panel = null, visible = false) }
		notifyOverlay()
		if (id != _media.value.itemId) host.playEpisode(id)
	}

	fun selectAudio(index: Int) {
		playbackController?.switchAudioStream(index)
		_tracks.update { it.copy(audioIndex = index) }
	}

	fun selectSubtitles(index: Int) {
		playbackController?.setSubtitleIndex(index)
		_tracks.update { it.copy(subtitleIndex = index) }
	}

	fun selectSpeed(speed: VideoSpeedController.SpeedSteps) {
		val controller = speedController() ?: return
		controller.currentSpeed = speed
		_settings.update { it.copy(speed = controller.currentSpeed) }
	}

	fun selectQuality(key: String) {
		val controller = qualityController()
		if (controller.currentQuality == key) return
		controller.currentQuality = key
		_settings.update { it.copy(quality = key) }
		playbackController?.refreshStream()
	}

	fun selectZoom(mode: ZoomMode) {
		playbackController?.setZoom(mode)
		_settings.update { it.copy(zoom = mode) }
	}

	private fun speedController(): VideoSpeedController? = speedController
		?: playbackController?.let { VideoSpeedController(it) }?.also { speedController = it }

	private fun qualityController(): VideoQualityController = qualityController
		?: VideoQualityController(userPreferences[UserPreferences.maxBitrate], userPreferences).also { qualityController = it }

	private fun readTracks() {
		val controller = playbackController ?: return
		val streamInfo = controller.currentStreamInfo
		val mediaSource = runCatching { controller.currentMediaSource }.getOrNull()

		val unknown = context.getString(R.string.lbl_bracket_unknown)
		val mono = context.getString(R.string.lbl_audio_mono)
		val stereo = context.getString(R.string.lbl_audio_stereo)
		val locale = context.resources.configuration.locales[0]
		val audio = streamInfo?.selectableAudioStreams.orEmpty().map { stream ->
			PlayerTrack(stream.index, stream.audioTrackLabel(unknown, mono, stereo, locale))
		}
		val subtitles = mediaSource?.mediaStreams.orEmpty()
			.filter { it.type == MediaStreamType.SUBTITLE }
			.map { stream -> PlayerTrack(stream.index, stream.displayTitle ?: stream.language ?: "") }
		// The audio index needs the playback options, which exist once the stream started
		val audioIndex = if (streamInfo != null) runCatching { controller.audioStreamIndex }.getOrDefault(-1) else -1

		_tracks.value = PlayerTracks(
			audio = audio,
			subtitles = subtitles,
			audioIndex = audioIndex,
			subtitleIndex = controller.subtitleStreamIndex,
		)
	}

	private fun readSettings() {
		val controller = playbackController ?: return
		_settings.value = PlayerSettings(
			speed = speedController()?.currentSpeed ?: VideoSpeedController.SpeedSteps.SPEED_1_00,
			quality = qualityController().currentQuality,
			zoom = controller.zoomMode,
		)
	}

	private fun loadEpisodes() {
		val media = _media.value
		val seriesId = media.seriesId ?: return
		val seasonId = media.seasonId ?: return
		if (episodesSeason == seasonId && _episodes.value != null) return

		episodesSeason = seasonId
		_episodes.value = null
		episodesJob?.cancel()
		episodesJob = owner.lifecycleScope.launch {
			val episodes = runCatching {
				withContext(Dispatchers.IO) {
					api.showApi.getEpisodes(
						GetEpisodesRequest(
							seriesId = seriesId,
							seasonId = seasonId,
							isMissing = false,
							fields = EpisodeFields,
							enableUserData = true,
						)
					).content.items
				}
			}.onFailure { error ->
				Timber.w(error, "Unable to load the episodes of the season")
			}.getOrNull()

			_episodes.value = episodes.orEmpty().map { it.toLookItem() }
		}
	}

	// The seek bar

	/**
	 * Moves the seek bar back or forward by the skip lengths of the settings. The player seeks there once the keys
	 * rest for a moment, or right away with [commitScrub].
	 */
	fun scrub(forward: Boolean) {
		val media = _media.value
		if (!media.canSeek) return

		val from = _controls.value.scrubMs ?: media.positionMs
		val to = if (forward) from + skipForwardMs else from - skipBackMs
		val target = if (media.durationMs > 0) to.coerceIn(0, media.durationMs) else to.coerceAtLeast(0)

		_controls.update { it.copy(scrubMs = target, interaction = it.interaction + 1) }
		loadThumbnail(target)

		seekJob?.cancel()
		seekJob = owner.lifecycleScope.launch {
			delay(SCRUB_SEEK_DELAY_MS)
			seekJob = null
			commitScrub()
		}
	}

	/**
	 * Seeks to where the seek bar was moved to. Returns false when it wasn't moved.
	 */
	fun commitScrub(): Boolean {
		val target = _controls.value.scrubMs ?: return false
		seekJob?.cancel()
		seekJob = null
		playbackController?.seek(target)
		_media.update { it.copy(positionMs = target) }
		_controls.update { it.copy(scrubMs = null) }
		clearThumbnail()
		return true
	}

	private fun cancelScrub() {
		seekJob?.cancel()
		seekJob = null
		_controls.update { it.copy(scrubMs = null) }
		clearThumbnail()
	}

	private fun clearThumbnail() {
		thumbnailRequest?.dispose()
		thumbnailRequest = null
		_thumbnail.value = null
	}

	/**
	 * Loads the trickplay picture of [positionMs], like the seek bar of the original controls.
	 */
	private fun loadThumbnail(positionMs: Long) {
		if (!userPreferences[UserPreferences.trickPlayEnabled]) return

		val controller = playbackController ?: return
		val item = controller.currentlyPlayingItem ?: return
		val mediaSource = runCatching { controller.currentMediaSource }.getOrNull() ?: return
		val mediaSourceId = mediaSource.id?.toUUIDOrNull() ?: return
		val info = item.trickplay?.get(mediaSource.id)?.values?.firstOrNull() ?: return

		val tile = trickplayTile(
			positionMs = positionMs,
			interval = info.interval,
			columns = info.tileWidth,
			rows = info.tileHeight,
			width = info.width,
			height = info.height,
		)
		val url = api.trickPlayApi.getTrickplayTileImageUrl(
			itemId = item.id,
			width = info.width,
			index = tile.index,
			mediaSourceId = mediaSourceId,
		)

		thumbnailRequest?.dispose()
		thumbnailRequest = imageLoader.enqueue(ImageRequest.Builder(context).apply {
			data(url)
			size(Size.ORIGINAL)
			httpHeaders(NetworkHeaders.Builder().apply {
				set(
					key = "Authorization",
					value = AuthorizationHeaderBuilder.buildHeader(
						api.clientInfo.name,
						api.clientInfo.version,
						api.deviceInfo.id,
						api.deviceInfo.name,
						api.accessToken
					)
				)
			}.build())
			transformations(SubsetTransformation(tile.x, tile.y, info.width, info.height))
			target(
				onSuccess = { image ->
					// Only the picture of where the bar is now, not of a moment it already moved past
					if (_controls.value.scrubMs == positionMs) {
						_thumbnail.value = PlayerThumbnail(positionMs, image.toBitmap().asImageBitmap())
					}
				}
			)
		}.build())
	}

	// Keys

	/**
	 * Handles a key before the buttons of the controls do. Returns true when it was handled here.
	 */
	fun onKeyEvent(event: KeyEvent): Boolean {
		val keyCode = event.keyCode
		return when (event.action) {
			KeyEvent.ACTION_DOWN -> {
				val handled = onKeyDown(keyCode, event)
				if (handled) handledKeys.add(keyCode) else handledKeys.remove(keyCode)
				handled
			}

			KeyEvent.ACTION_UP -> handledKeys.remove(keyCode)
			else -> false
		}
	}

	@Suppress("CyclomaticComplexMethod", "LongMethod")
	private fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
		val controller = playbackController ?: return false
		val state = _controls.value
		val shown = state.visible || state.panel != null

		// Any key closes the information over the paused video, the media keys still do what they do
		if (state.pausedInfo) {
			_controls.update { it.copy(pausedInfo = false) }
			if (keyCode !in MediaKeys) return true
		}

		if (!shown && host.handleSkipPromptKey(keyCode)) return true

		when (keyCode) {
			KeyEvent.KEYCODE_MEDIA_STOP -> {
				host.closePlayer()
				return true
			}

			KeyEvent.KEYCODE_MEDIA_PLAY -> {
				if (!controller.isPlaying) controller.play(controller.currentPosition)
				return true
			}

			KeyEvent.KEYCODE_MEDIA_PAUSE -> {
				controller.pause()
				return true
			}

			KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
				controller.playPause()
				return true
			}

			KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2 -> {
				if (controller.canSeek()) {
					skipForward()
					if (state.panel == null) showControls()
				}
				return true
			}

			KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2 -> {
				if (controller.canSeek()) {
					skipBack()
					if (state.panel == null) showControls()
				}
				return true
			}

			KeyEvent.KEYCODE_MEDIA_NEXT -> {
				if (controller.hasNextItem()) controller.next()
				return true
			}

			KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
				if (controller.hasPreviousItem()) controller.prev()
				return true
			}
		}

		if (keyCode in BackKeys) {
			return when {
				state.panel != null -> {
					closePanel()
					true
				}

				state.visible -> {
					hideControls()
					true
				}

				// Back goes on to the player screen, which closes the player
				else -> false
			}
		}

		// The audio and subtitle track shortcuts of the settings open the panel of both
		if (keyCode !in NavigationKeys && keyCode != KeyEvent.KEYCODE_UNKNOWN && (
				keyCode == userPreferences[UserPreferences.shortcutAudioTrack] ||
					keyCode == userPreferences[UserPreferences.shortcutSubtitleTrack]
				)
		) {
			openPanel(PlayerPanel.AUDIO_SUBTITLES)
			return true
		}

		if (shown) {
			interact()
			return false
		}

		// The controls are hidden
		return when (keyCode) {
			KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
				if (controller.canSeek() && userPreferences[UserPreferences.dpadSkipWhenHidden]) {
					// Holding the key skips once instead of once for every key repeat
					if (event.repeatCount == 0) {
						if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) controller.fastForward()
						else controller.rewind()
					}
				} else {
					showControls()
				}
				true
			}

			KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
				// Pauses or plays, like the original controls, which show then
				if (controller.canSeek()) controller.playPause()
				showControls()
				true
			}

			KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
				showControls()
				true
			}

			else -> false
		}
	}

	private companion object {
		/**
		 * How long Left and Right have to rest on the seek bar before the player seeks.
		 */
		const val SCRUB_SEEK_DELAY_MS = 700L

		val EpisodeFields = setOf(ItemFields.OVERVIEW, ItemFields.PRIMARY_IMAGE_ASPECT_RATIO)

		val BackKeys = setOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE)

		val NavigationKeys = setOf(
			KeyEvent.KEYCODE_DPAD_UP,
			KeyEvent.KEYCODE_DPAD_DOWN,
			KeyEvent.KEYCODE_DPAD_LEFT,
			KeyEvent.KEYCODE_DPAD_RIGHT,
			KeyEvent.KEYCODE_DPAD_CENTER,
			KeyEvent.KEYCODE_ENTER,
			KeyEvent.KEYCODE_NUMPAD_ENTER,
			KeyEvent.KEYCODE_BACK,
			KeyEvent.KEYCODE_BUTTON_B,
			KeyEvent.KEYCODE_ESCAPE,
		)

		val MediaKeys = setOf(
			KeyEvent.KEYCODE_MEDIA_PLAY,
			KeyEvent.KEYCODE_MEDIA_PAUSE,
			KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
			KeyEvent.KEYCODE_MEDIA_STOP,
			KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
			KeyEvent.KEYCODE_MEDIA_REWIND,
			KeyEvent.KEYCODE_MEDIA_NEXT,
			KeyEvent.KEYCODE_MEDIA_PREVIOUS,
		)
	}
}
