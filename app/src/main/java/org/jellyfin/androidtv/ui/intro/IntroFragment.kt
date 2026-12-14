package org.jellyfin.androidtv.ui.intro

import android.content.ContentResolver
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.annotation.OptIn
import androidx.fragment.app.Fragment
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.koin.android.ext.android.inject
import timber.log.Timber
import kotlin.time.Duration.Companion.seconds

/**
 * Plays the bundled DUNE intro full-screen, then opens what comes next in its place: the video player at
 * [ARGUMENT_POSITION], or the home screen when [ARGUMENT_OPENS_HOME] is set (the intro when the app opens).
 *
 * The intro is a screen of its own, with a short-lived player of its own. Before playback it is not an item in the
 * player's queue, so the video player, its reports to the server, next up and "Are you still watching?" never see it,
 * and nothing in them changes. The next screen only opens when the intro is over, so two players never hold a video
 * decoder at the same time, and the home screen doesn't load (or play theme music) behind it.
 *
 * - Any key of the remote skips it, Back too. The volume keys still change the volume.
 * - It never stands in the way: when the intro can't play, or takes too long, the next screen opens.
 * - It plays from the app's own resources, nothing is loaded from the network or written to the storage.
 * - When the screen is covered while the intro plays, for example by the home screen of the TV, the intro stops. On
 *   return the next screen opens straight away.
 */
class IntroFragment : Fragment(), View.OnKeyListener {
	companion object {
		const val ARGUMENT_POSITION = "Position"
		const val ARGUMENT_OPENS_HOME = "OpensHome"

		/**
		 * The longest the intro may take, loading included, before the next screen opens anyway.
		 */
		private val TIMEOUT = 12.seconds

		private val VOLUME_KEYS = setOf(
			KeyEvent.KEYCODE_VOLUME_UP,
			KeyEvent.KEYCODE_VOLUME_DOWN,
			KeyEvent.KEYCODE_VOLUME_MUTE,
		)
	}

	private val navigationRepository by inject<NavigationRepository>()
	private val handler = Handler(Looper.getMainLooper())
	private var surfaceView: SurfaceView? = null
	private var player: ExoPlayer? = null
	private var played = false
	private var finished = false

	/**
	 * Keys pressed while the intro shows. A key only skips when it was pressed here as well: the key that started
	 * playback may come up after the intro appeared.
	 */
	private val pressedKeys = mutableSetOf<Int>()

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
		val context = requireContext()
		val surface = SurfaceView(context)
		surfaceView = surface
		return FrameLayout(context).apply {
			setBackgroundColor(Color.BLACK)
			addView(
				surface,
				FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER),
			)
		}
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)

		// Back skips the intro instead of leaving it, should it get here instead of to the key listener
		requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
			override fun handleOnBackPressed() = finish()
		})
	}

	override fun onStart() {
		super.onStart()

		// The intro plays once, when the screen comes back the next screen opens. Not from within onStart: the navigation
		// changes the fragments
		if (played) handler.post(::finish)
		else play()
	}

	override fun onStop() {
		releasePlayer()
		super.onStop()
	}

	override fun onDestroyView() {
		releasePlayer()
		surfaceView = null
		super.onDestroyView()
	}

	override fun onKey(v: View?, keyCode: Int, event: KeyEvent?): Boolean {
		if (event == null || keyCode in VOLUME_KEYS) return false

		when (event.action) {
			KeyEvent.ACTION_DOWN -> pressedKeys.add(keyCode)
			KeyEvent.ACTION_UP -> if (pressedKeys.remove(keyCode)) finish()
		}

		// The intro takes every other key, so none reaches the screen behind it or the player that follows
		return true
	}

	private fun play() {
		played = true
		handler.postDelayed(::finish, TIMEOUT.inWholeMilliseconds)

		runCatching { startPlayer() }.onFailure { err ->
			Timber.w(err, "The intro could not be started")
			releasePlayer()
			// Not from within onStart: the player screen opens a moment later
			handler.post(::finish)
		}
	}

	@OptIn(UnstableApi::class)
	private fun startPlayer() {
		val context = requireContext()
		val uri = Uri.Builder()
			.scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
			.authority(context.packageName)
			.appendPath(R.raw.dune_intro.toString())
			.build()

		val player = ExoPlayer.Builder(context)
			.setUsePlatformDiagnostics(false)
			.build()
		this.player = player

		player.setAudioAttributes(
			AudioAttributes.Builder()
				.setUsage(C.USAGE_MEDIA)
				.setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
				.build(),
			true,
		)
		player.addListener(object : Player.Listener {
			override fun onPlaybackStateChanged(playbackState: Int) {
				if (playbackState == Player.STATE_ENDED) handler.post(::finish)
			}

			override fun onPlayerError(error: PlaybackException) {
				Timber.w(error, "The intro could not be played")
				handler.post(::finish)
			}
		})
		player.setVideoSurfaceView(surfaceView)
		player.setMediaItem(MediaItem.fromUri(uri))
		player.prepare()
		player.play()
	}

	private fun releasePlayer() {
		handler.removeCallbacksAndMessages(null)
		player?.let {
			it.clearVideoSurface()
			it.release()
		}
		player = null
	}

	/**
	 * Ends the intro and opens the next screen in its place. Only once, and only while this screen is shown: when another
	 * screen replaced it, this one is gone and its player and timeout with it.
	 */
	private fun finish() {
		if (finished || !isAdded) return
		finished = true

		releasePlayer()
		val args = arguments
		if (args?.getBoolean(ARGUMENT_OPENS_HOME, false) == true) {
			// The intro was the first screen, the home screen starts over in its place
			navigationRepository.reset(clearHistory = true)
		} else {
			val position = args?.getInt(ARGUMENT_POSITION, 0) ?: 0
			navigationRepository.navigate(Destinations.videoPlayer(position), true)
		}
	}
}
