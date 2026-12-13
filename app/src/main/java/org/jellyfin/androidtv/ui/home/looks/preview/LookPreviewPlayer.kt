package org.jellyfin.androidtv.ui.home.looks.preview

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Plays the clips of previews, muted or with their sound.
 */
interface LookPreviewPlayer {
	/**
	 * The player whose video the preview shows.
	 */
	val player: Player?

	/**
	 * Plays the clip of [stream] over and over, and tells [events] what happens.
	 */
	fun start(stream: LookPreviewStream, events: Events)

	/**
	 * Stops playing and drops the clip from memory. The player stays for the next preview.
	 */
	fun stop()

	/**
	 * Frees the player and its decoder. The player can't be used anymore.
	 */
	fun release()

	interface Events {
		/**
		 * A frame of the clip shows: the first one, and the first one each time the clip starts over.
		 */
		fun onFirstFrame()

		/**
		 * The clip ends in a moment, and then starts over.
		 */
		fun onLoopEnd()

		/**
		 * The whole clip is in memory, the server isn't needed anymore.
		 */
		fun onBuffered()

		/**
		 * The player waits for the clip to load (true), or plays again (false).
		 */
		fun onBuffering(buffering: Boolean)

		/**
		 * The preview can't play. [refused] when the server didn't let the user have the stream.
		 */
		fun onError(refused: Boolean)
	}
}

/**
 * A [LookPreviewPlayer] with ExoPlayer. The clip only lives in the player's memory: the player loads it once, and
 * plays it again from its buffer. Nothing is written to the storage of the TV.
 *
 * - A muted player ([volume] 0) has only a video renderer, so no sound decoder runs and it never takes the audio
 *   focus. With a [volume], the sound plays at it, fades in with the picture and fades out before the clip starts
 *   over.
 * - The buffer ahead of the playback position holds the whole clip, and the buffer behind it keeps the clip from
 *   the key frame before its start, so going back to the start stays in memory. [MAX_BUFFER_BYTES] caps it all.
 * - At the end a ready-made clip starts over by seeking back to its start. A repeat mode would load it again.
 * - A transcoded clip plays once and stays at its end, faded out. Once the player has it all, the server's
 *   transcode is stopped, and going back to the start can load the first segments again: the server then starts
 *   a new transcode that nothing stops, and converts the rest of the video.
 */
@OptIn(UnstableApi::class)
class ExoLookPreviewPlayer(
	context: Context,
	private val dataSourceFactory: DataSource.Factory,
	/**
	 * The volume of the sound from 0 to 1, 0 for muted previews.
	 */
	private val volume: Float = 0f,
) : LookPreviewPlayer {
	companion object {
		/**
		 * The most memory the player uses for the clip. A clip is about 30 seconds plus up to two HLS segments of 3
		 * seconds at [LOOK_PREVIEW_BITRATE], about 11 MB.
		 */
		const val MAX_BUFFER_BYTES = 24 * 1024 * 1024

		/**
		 * The buffer ahead of the playback position, and the one behind it: the clip and its segments at both ends
		 * with room to spare.
		 */
		val BUFFER = 40.seconds

		/**
		 * The video fades out this long before the clip ends, see [LookPreviewPlayer.Events.onLoopEnd].
		 */
		val LOOP_FADE = 250.milliseconds

		private const val BUFFER_FOR_PLAYBACK_MS = 1_000
		private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 2_000
		private const val BUFFERED_RECHECK_MS = 250L
		private const val FADE_STEPS = 5
		private const val FADE_IN_MS = 400L
		private const val HTTP_UNAUTHORIZED = 401
		private const val HTTP_FORBIDDEN = 403
	}

	private val handler = Handler(Looper.getMainLooper())
	private var exoPlayer: ExoPlayer? = createPlayer(context.applicationContext)
	private var listener: Player.Listener? = null
	private var loopEnd: PlayerMessage? = null

	override val player: Player? get() = exoPlayer

	override fun start(stream: LookPreviewStream, events: LookPreviewPlayer.Events) {
		val player = exoPlayer ?: return
		stop()

		val clip = stream.clip
		// A ready-made clip is one MP4 file, a transcode comes over HLS
		val media = MediaItem.fromUri(stream.url)
		val video = if (stream.file) {
			ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(media)
		} else {
			HlsMediaSource.Factory(dataSourceFactory).createMediaSource(media)
		}
		val source = ClippingMediaSource.Builder(video)
			.setStartPositionMs(clip.start.inWholeMilliseconds)
			.setEndPositionMs(clip.end.inWholeMilliseconds)
			.build()

		player.volume = 0f
		val listener = PreviewListener(
			player = player,
			events = events,
			handler = handler,
			loops = stream.file,
			onFrame = { fadeTo(volume, FADE_IN_MS) },
		)
		this.listener = listener
		player.addListener(listener)
		player.setMediaSource(source)
		player.prepare()
		player.playWhenReady = true

		// Kept after it was sent, so it comes again each time the clip plays
		loopEnd = player.createMessage { _, _ ->
			fadeTo(0f, LOOP_FADE.inWholeMilliseconds)
			events.onLoopEnd()
		}
			.setPosition((clip.length - LOOP_FADE).coerceAtLeast(Duration.ZERO).inWholeMilliseconds)
			.setLooper(Looper.getMainLooper())
			.setDeleteAfterDelivery(false)
			.send()
	}

	override fun stop() {
		val player = exoPlayer ?: return
		loopEnd?.cancel()
		loopEnd = null
		handler.removeCallbacksAndMessages(null)
		listener?.let(player::removeListener)
		listener = null
		// Stopping releases the clip in the buffer
		player.stop()
		player.clearMediaItems()
	}

	/**
	 * Moves the volume to [target] in a few steps over [millis], when the preview has sound.
	 */
	private fun fadeTo(target: Float, millis: Long) {
		val player = exoPlayer ?: return
		if (volume <= 0f) return

		handler.removeCallbacksAndMessages(FADE_TOKEN)
		val from = player.volume
		for (step in 1..FADE_STEPS) {
			val level = from + (target - from) * step / FADE_STEPS
			val at = SystemClock.uptimeMillis() + millis * step / FADE_STEPS
			handler.postAtTime({ exoPlayer?.volume = level }, FADE_TOKEN, at)
		}
	}

	override fun release() {
		stop()
		exoPlayer?.release()
		exoPlayer = null
	}

	private fun createPlayer(context: Context): ExoPlayer {
		val bufferMs = BUFFER.inWholeMilliseconds.toInt()
		val loadControl = DefaultLoadControl.Builder()
			.setBufferDurationsMs(bufferMs, bufferMs, BUFFER_FOR_PLAYBACK_MS, BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS)
			.setBackBuffer(bufferMs, true)
			.setTargetBufferBytes(MAX_BUFFER_BYTES)
			.setPrioritizeTimeOverSizeThresholds(false)
			.build()

		// Muted, only video: without an audio renderer no sound is decoded, and the player never asks for the audio
		// focus
		val withSound = volume > 0f
		val renderersFactory = RenderersFactory { eventHandler, videoListener, audioListener, _, _ ->
			val video = MediaCodecVideoRenderer.Builder(context)
				.setEnableDecoderFallback(true)
				.setAllowedJoiningTimeMs(DefaultRenderersFactory.DEFAULT_ALLOWED_VIDEO_JOINING_TIME_MS)
				.setEventHandler(eventHandler)
				.setEventListener(videoListener)
				.setMaxDroppedFramesToNotify(DefaultRenderersFactory.MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
				.build()
			if (!withSound) return@RenderersFactory arrayOf<Renderer>(video)

			val audio = MediaCodecAudioRenderer(
				context,
				MediaCodecSelector.DEFAULT,
				eventHandler,
				audioListener,
				DefaultAudioSink.Builder(context).build(),
			)
			arrayOf<Renderer>(video, audio)
		}

		return ExoPlayer.Builder(context, renderersFactory)
			.setLoadControl(loadControl)
			.setUsePlatformDiagnostics(false)
			.build()
			.apply {
				trackSelectionParameters = trackSelectionParameters.buildUpon()
					.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !withSound)
					.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
					.setTrackTypeDisabled(C.TRACK_TYPE_IMAGE, true)
					.build()
				volume = 0f
				repeatMode = Player.REPEAT_MODE_OFF
				if (withSound) {
					val attributes = AudioAttributes.Builder()
						.setUsage(C.USAGE_MEDIA)
						.setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
						.build()
					setAudioAttributes(attributes, true)
				}
			}
	}

	private class PreviewListener(
		private val player: ExoPlayer,
		private val events: LookPreviewPlayer.Events,
		private val handler: Handler,
		/**
		 * True for a ready-made clip, which starts over at its end. A transcoded clip plays once.
		 */
		private val loops: Boolean,
		private val onFrame: () -> Unit,
	) : Player.Listener {
		private var buffered = false

		override fun onRenderedFirstFrame() {
			onFrame()
			events.onFirstFrame()
		}

		override fun onPlaybackStateChanged(playbackState: Int) {
			when (playbackState) {
				Player.STATE_BUFFERING -> events.onBuffering(true)
				Player.STATE_READY -> events.onBuffering(false)
				// A ready-made clip starts over, from memory. A transcoded one stays at its end, already faded out
				Player.STATE_ENDED -> if (loops) player.seekTo(0)
				else -> Unit
			}
		}

		override fun onIsLoadingChanged(isLoading: Boolean) {
			// The buffered position can follow a moment later
			if (!isLoading) handler.postDelayed(::checkBuffered, BUFFERED_RECHECK_MS)
		}

		override fun onEvents(player: Player, events: Player.Events) = checkBuffered()

		override fun onPlayerError(error: PlaybackException) {
			val cause = error.cause
			val refused = cause is HttpDataSource.InvalidResponseCodeException &&
				(cause.responseCode == HTTP_UNAUTHORIZED || cause.responseCode == HTTP_FORBIDDEN)
			events.onError(refused)
		}

		/**
		 * Tells when the player loaded the whole clip: it stopped loading, and has everything up to the end.
		 */
		private fun checkBuffered() {
			if (buffered || player.isLoading || player.playbackState == Player.STATE_IDLE) return

			val duration = player.duration
			if (duration != C.TIME_UNSET && player.bufferedPosition >= duration) {
				buffered = true
				events.onBuffered()
			}
		}
	}
}

/**
 * Marks the volume steps of a fade in the handler's queue.
 */
private val FADE_TOKEN = Any()
