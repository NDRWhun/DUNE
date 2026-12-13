package org.jellyfin.androidtv.ui.home.looks.preview

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.constant.Codec
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.extensions.delete
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.mediaInfoApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.videoApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.EncodingContext
import org.jellyfin.sdk.model.api.LocationType
import org.jellyfin.sdk.model.api.MediaProtocol
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.PlaybackErrorCode
import org.jellyfin.sdk.model.api.PlaybackInfoDto
import org.jellyfin.sdk.model.api.PlaybackInfoResponse
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.request.GetEpisodesRequest
import org.jellyfin.sdk.model.api.request.GetSeasonsRequest
import org.jellyfin.sdk.model.deviceprofile.buildDeviceProfile
import timber.log.Timber
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The most a preview's stream uses, picture and sound together. A clip of 30 seconds is then about 10 MB, which
 * the player keeps in memory (see [ExoLookPreviewPlayer]).
 */
const val LOOK_PREVIEW_BITRATE = 2_500_000

private const val PREVIEW_MAX_WIDTH = 1280
private const val PREVIEW_MAX_HEIGHT = 720
private const val PREVIEW_MAX_FRAMERATE = 30
private const val PREVIEW_BIT_DEPTH = 8
private const val HTTP_FORBIDDEN = 403
private const val TICKS_PER_MILLISECOND = 10_000

/**
 * The name of a title's ready-made preview clip: a theme video in the title's backdrops folder, made on the server
 * as backdrops/dune-preview.mp4. Jellyfin names a theme video after its file.
 */
const val LOOK_PREVIEW_CLIP_NAME = "dune-preview"

/**
 * The device profile of previews. Nothing plays directly: the server transcodes everything to H.264 of at most
 * 720p and 30 frames per second over HLS, so a preview never takes the TV's HEVC or AV1 decoder. The sound is AAC
 * with [audioChannels]: mono, the smallest the server makes, for a muted preview, whose player leaves it out.
 */
fun createLookPreviewDeviceProfile(audioChannels: Int = 1): DeviceProfile = buildDeviceProfile {
	name = "AndroidTV-Preview"

	maxStreamingBitrate = LOOK_PREVIEW_BITRATE
	maxStaticBitrate = LOOK_PREVIEW_BITRATE

	transcodingProfile {
		type = DlnaProfileType.VIDEO
		context = EncodingContext.STREAMING

		container = Codec.Container.TS
		protocol = MediaStreamProtocol.HLS

		videoCodec(Codec.Video.H264)
		audioCodec(Codec.Audio.AAC)
		maxAudioChannels = audioChannels.toString()

		copyTimestamps = false
		enableSubtitlesInManifest = false
	}

	codecProfile {
		type = CodecType.VIDEO
		codec = Codec.Video.H264

		conditions {
			ProfileConditionValue.WIDTH lowerThanOrEquals PREVIEW_MAX_WIDTH
			ProfileConditionValue.HEIGHT lowerThanOrEquals PREVIEW_MAX_HEIGHT
			ProfileConditionValue.VIDEO_FRAMERATE lowerThanOrEquals PREVIEW_MAX_FRAMERATE
			ProfileConditionValue.VIDEO_BIT_DEPTH lowerThanOrEquals PREVIEW_BIT_DEPTH
			ProfileConditionValue.VIDEO_RANGE_TYPE inCollection listOf("SDR")
		}
	}
}

/**
 * What previews ask the server for: a transcode only, without subtitles, and never a copy of the original video
 * or sound, so the stream stays within [LOOK_PREVIEW_BITRATE].
 */
fun createLookPreviewPlaybackInfo(audioChannels: Int = 1) = PlaybackInfoDto(
	deviceProfile = createLookPreviewDeviceProfile(audioChannels),
	maxStreamingBitrate = LOOK_PREVIEW_BITRATE,
	maxAudioChannels = audioChannels,
	subtitleStreamIndex = -1,
	enableDirectPlay = false,
	enableDirectStream = false,
	enableTranscoding = true,
	allowVideoStreamCopy = false,
	allowAudioStreamCopy = false,
	alwaysBurnInSubtitleWhenTranscoding = false,
	autoOpenLiveStream = false,
)

/**
 * The stream of a preview, with the part of the video it plays.
 */
data class LookPreviewStream(
	/**
	 * The HLS address of the transcode, the one the server made with the server's address before it, or the
	 * address of a ready-made clip.
	 */
	val url: String,
	/**
	 * The play session of the transcode, to stop it. Null for a ready-made clip, which the server sends as it is.
	 */
	val playSessionId: String?,
	val clip: LookPreviewClip,
	/**
	 * True for a ready-made clip: one MP4 file instead of HLS.
	 */
	val file: Boolean = false,
)

sealed interface LookPreviewResult {
	data class Ready(val stream: LookPreviewStream) : LookPreviewResult

	/**
	 * The title has no preview, for example without a video, too short, or not playable.
	 */
	data object Unavailable : LookPreviewResult

	/**
	 * The server doesn't transcode for this user, so no title has a preview.
	 */
	data object Refused : LookPreviewResult
}

/**
 * The stream for a preview of [clip] from the server's playback information, the way
 * JellyfinMediaStreamResolver takes a transcode: the first file of the video, and its transcoding address made
 * complete with [ApiClient.createUrl].
 */
fun lookPreviewResult(api: ApiClient, info: PlaybackInfoResponse, clip: LookPreviewClip): LookPreviewResult {
	if (info.errorCode == PlaybackErrorCode.NOT_ALLOWED) return LookPreviewResult.Refused

	val source = info.mediaSources.firstOrNull { source -> source.protocol == MediaProtocol.FILE && !source.isRemote }
		?: return LookPreviewResult.Unavailable
	if (source.mediaStreams.orEmpty().none { stream -> stream.type == MediaStreamType.VIDEO }) {
		return LookPreviewResult.Unavailable
	}
	// The server only turns transcoding off when the user may not transcode anything
	if (!source.supportsTranscoding) return LookPreviewResult.Refused

	val transcodingUrl = source.transcodingUrl
	val playSessionId = info.playSessionId
	if (transcodingUrl == null || source.transcodingSubProtocol != MediaStreamProtocol.HLS || playSessionId == null) {
		return LookPreviewResult.Unavailable
	}

	return LookPreviewResult.Ready(
		LookPreviewStream(
			url = api.createUrl(transcodingUrl, ignorePathParameters = true),
			playSessionId = playSessionId,
			clip = clip,
		)
	)
}

/**
 * The requests that find the episode a series or season previews.
 */
object LookPreviewQueries {
	/**
	 * The seasons of a series that have episodes, see [firstRegularSeason].
	 */
	fun seasons(seriesId: UUID) = GetSeasonsRequest(
		seriesId = seriesId,
		isMissing = false,
		enableImages = false,
		enableUserData = false,
	)

	/**
	 * The first episode of a season that has a video, with where it was left.
	 */
	fun firstEpisode(seriesId: UUID, seasonId: UUID) = GetEpisodesRequest(
		seriesId = seriesId,
		seasonId = seasonId,
		isMissing = false,
		limit = 1,
		enableImages = false,
		enableUserData = true,
	)
}

/**
 * Finds the video a title previews, and the stream of its preview.
 */
interface LookPreviewSource {
	/**
	 * The stream of [item]'s preview: of the video [LookItem.previewPick] says, and the part of it that
	 * [lookPreviewClip] picks with [random].
	 */
	suspend fun prepare(item: LookItem, random: Random): LookPreviewResult

	/**
	 * Ends the server's transcode of a preview, when the player has the whole clip or the preview stopped.
	 */
	suspend fun stop(stream: LookPreviewStream)
}

/**
 * The server requests of [ApiLookPreviewSource].
 */
interface LookPreviewServer {
	suspend fun item(id: UUID): BaseItemDto
	suspend fun seasons(request: GetSeasonsRequest): List<BaseItemDto>
	suspend fun episodes(request: GetEpisodesRequest): List<BaseItemDto>
	suspend fun playbackInfo(itemId: UUID, data: PlaybackInfoDto): PlaybackInfoResponse
	suspend fun stopEncoding(playSessionId: String)

	/**
	 * The theme videos of the title [itemId] itself, without those of the folders above it.
	 */
	suspend fun themeVideos(itemId: UUID): List<BaseItemDto>

	/**
	 * The address of the video [itemId] as it is, with the sign-in, like direct play.
	 */
	fun fileUrl(itemId: UUID): String
}

class ApiLookPreviewServer(private val api: ApiClient) : LookPreviewServer {
	override suspend fun item(id: UUID): BaseItemDto = api.libraryApi.getItem(id).content

	override suspend fun seasons(request: GetSeasonsRequest): List<BaseItemDto> =
		api.showApi.getSeasons(request).content.items

	override suspend fun episodes(request: GetEpisodesRequest): List<BaseItemDto> =
		api.showApi.getEpisodes(request).content.items

	override suspend fun playbackInfo(itemId: UUID, data: PlaybackInfoDto): PlaybackInfoResponse =
		api.mediaInfoApi.getPostedPlaybackInfo(itemId, data).content

	override suspend fun stopEncoding(playSessionId: String) {
		// The address isn't in the SDK, like in PlaybackManager.stopEncoding
		api.delete<Unit>(
			"/Videos/ActiveEncodings",
			queryParameters = mapOf("deviceId" to api.deviceInfo.id, "playSessionId" to playSessionId),
		)
	}

	override suspend fun themeVideos(itemId: UUID): List<BaseItemDto> =
		api.libraryApi.getThemeVideos(itemId, inheritFromParent = false).content.items

	override fun fileUrl(itemId: UUID): String = api.videoApi.getVideoStreamUrl(itemId = itemId, static = true)
}

class ApiLookPreviewSource(
	private val api: ApiClient,
	private val server: LookPreviewServer = ApiLookPreviewServer(api),
	/**
	 * The channels of the sound: 1 for muted previews, 2 for previews with sound.
	 */
	private val audioChannels: Int = 1,
) : LookPreviewSource {
	override suspend fun prepare(item: LookItem, random: Random): LookPreviewResult = withContext(Dispatchers.IO) {
		readyClip(item)?.let { stream -> return@withContext LookPreviewResult.Ready(stream) }

		val video = previewVideo(item) ?: return@withContext LookPreviewResult.Unavailable
		val clip = lookPreviewClip(video, random) ?: return@withContext LookPreviewResult.Unavailable
		open(video, clip)
	}

	/**
	 * The video [item] previews, or null when it has none: a movie or episode itself, the first episode of a
	 * season, or the first episode of a series' first regular season.
	 */
	suspend fun previewVideo(item: LookItem): BaseItemDto? = withContext(Dispatchers.IO) {
		val video = when (item.previewPick) {
			LookPreviewPick.ITSELF -> server.item(item.id)
			LookPreviewPick.FIRST_EPISODE -> item.seriesId?.let { seriesId -> firstEpisode(seriesId, item.id) }
			LookPreviewPick.FIRST_REGULAR_EPISODE -> firstRegularSeason(server.seasons(LookPreviewQueries.seasons(item.id)))
				?.let { season -> firstEpisode(item.id, season.id) }

			null -> null
		}
		video?.takeIf { it.mediaType == MediaType.VIDEO && it.locationType != LocationType.VIRTUAL }
	}

	/**
	 * The ready-made clip of [item], which plays at once without a transcode, or null when it has none. The server
	 * makes these for movies and series (see [LOOK_PREVIEW_CLIP_NAME]); without one the preview is transcoded.
	 */
	suspend fun readyClip(item: LookItem): LookPreviewStream? = withContext(Dispatchers.IO) {
		val videos = try {
			server.themeVideos(item.id)
		} catch (error: CancellationException) {
			throw error
		} catch (@Suppress("TooGenericExceptionCaught") error: Exception) {
			Timber.w(error, "No theme videos for %s", item.id)
			emptyList()
		}
		val video = videos.firstOrNull { it.name.equals(LOOK_PREVIEW_CLIP_NAME, ignoreCase = true) }
			?: return@withContext null

		val runtime = video.runTimeTicks?.let { ticks -> (ticks / TICKS_PER_MILLISECOND).milliseconds }
		val length = runtime?.takeIf { it > Duration.ZERO }?.coerceAtMost(LookPreviewClip.LENGTH) ?: LookPreviewClip.LENGTH
		LookPreviewStream(
			url = server.fileUrl(video.id),
			playSessionId = null,
			clip = LookPreviewClip(start = Duration.ZERO, end = length),
			file = true,
		)
	}

	private suspend fun firstEpisode(seriesId: UUID, seasonId: UUID): BaseItemDto? =
		server.episodes(LookPreviewQueries.firstEpisode(seriesId, seasonId)).firstOrNull()

	/**
	 * Asks the server for the stream of [clip] of [video]. The server tests use it with the clips of their short
	 * videos.
	 */
	suspend fun open(video: BaseItemDto, clip: LookPreviewClip): LookPreviewResult = withContext(Dispatchers.IO) {
		val info = try {
			server.playbackInfo(video.id, createLookPreviewPlaybackInfo(audioChannels))
		} catch (error: InvalidStatusException) {
			// The user may not play media
			if (error.status == HTTP_FORBIDDEN) return@withContext LookPreviewResult.Refused
			throw error
		}
		lookPreviewResult(api, info, clip)
	}

	override suspend fun stop(stream: LookPreviewStream) = withContext(Dispatchers.IO) {
		// A ready-made clip has no transcode to stop
		stream.playSessionId?.let { server.stopEncoding(it) } ?: Unit
	}
}
