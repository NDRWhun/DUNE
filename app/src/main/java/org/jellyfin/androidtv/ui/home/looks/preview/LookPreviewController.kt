package org.jellyfin.androidtv.ui.home.looks.preview

import androidx.media3.common.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import timber.log.Timber
import java.util.UUID
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * What the looks show of the preview: whose video it is ([owner], the composable that asked for it), the player that
 * plays it, and whether the video shows over the title's picture.
 */
data class LookPreviewState(
	val owner: Any? = null,
	val player: Player? = null,
	val visible: Boolean = false,
)

/**
 * Titles without a preview, and whether the server refused previews, for as long as the home screen lives.
 */
class LookPreviewMemory {
	private val skipped = mutableSetOf<UUID>()

	/**
	 * The server doesn't let the user have transcodes, so no title has a preview.
	 */
	var refused: Boolean = false
		private set

	fun skip(id: UUID) {
		skipped += id
	}

	fun isSkipped(id: UUID) = id in skipped

	fun refuse() {
		refused = true
	}
}

/**
 * Plays the preview of the title that focus rests on, for the Ember, Lumina and Nocturne looks.
 *
 * - A preview starts when focus stayed on a title for [START_DELAY], and shows from its first frame.
 * - It stops when focus moves, on Back, when the screensaver shows, and before another screen opens. After Back and
 *   the screensaver, and after [IDLE_LIMIT] without a key press, the next key press brings previews back.
 * - A title whose preview fails, or that has none, isn't tried again. When the server refuses the stream, previews
 *   stay off.
 * - The server's transcode stops when the player has the whole clip in memory, and when the preview stops.
 *
 * Every function runs on the main thread, like the player.
 */
@Suppress("TooManyFunctions")
class LookPreviewController(
	private val scope: CoroutineScope,
	private val source: LookPreviewSource,
	private val memory: LookPreviewMemory,
	private val createPlayer: () -> LookPreviewPlayer,
	private val random: Random = Random.Default,
) {
	companion object {
		/**
		 * How long focus stays on a title before its preview starts.
		 */
		val START_DELAY = 2.seconds

		/**
		 * How long the video takes to fade out when the preview stops.
		 */
		val FADE_OUT = 200.milliseconds

		/**
		 * Previews stop after this long without a key press.
		 */
		val IDLE_LIMIT = 5.minutes

		/**
		 * A preview that waits this long for its video fails.
		 */
		val STALL_LIMIT = 30.seconds
	}

	private class Target(val item: LookItem, val owner: Any)

	private inner class Session(val target: Target) : LookPreviewPlayer.Events {
		var stream: LookPreviewStream? = null
		var rendered = false

		private val current get() = session === this

		override fun onFirstFrame() {
			if (!current) return
			rendered = true
			stallJob?.cancel()
			_state.update { state -> state.copy(visible = true) }
		}

		override fun onLoopEnd() {
			if (current) _state.update { state -> state.copy(visible = false) }
		}

		override fun onBuffered() {
			if (current) stopTranscode(this)
		}

		override fun onBuffering(buffering: Boolean) {
			if (!current) return
			if (buffering) watch(this)
			else if (rendered) stallJob?.cancel()
		}

		override fun onError(refused: Boolean) {
			if (current) fail(this, refused)
		}
	}

	private val _state = MutableStateFlow(LookPreviewState())
	val state: StateFlow<LookPreviewState> = _state.asStateFlow()

	private var target: Target? = null
	private var session: Session? = null
	private var ending: Session? = null
	private var player: LookPreviewPlayer? = null

	private var startJob: Job? = null
	private var fadeJob: Job? = null
	private var stallJob: Job? = null
	private var idleJob: Job? = null

	private var held = false
	private var closed = false

	init {
		restartIdleTimer()
	}

	/**
	 * Focus rests on [item], shown by [owner]. Its preview starts after [START_DELAY].
	 */
	fun focus(item: LookItem, owner: Any) {
		if (closed) return
		val current = target
		if (current != null && current.owner === owner && current.item.id == item.id) return

		target = Target(item, owner)
		schedule()
	}

	/**
	 * Focus left the title [owner] shows.
	 */
	fun unfocus(owner: Any) {
		if (target?.owner !== owner) return

		target = null
		schedule()
	}

	/**
	 * A key was pressed, [back] for the Back key. Back stops the preview, other keys bring previews back after Back,
	 * the screensaver or a long time without key presses.
	 */
	fun onKey(back: Boolean) {
		if (closed) return
		restartIdleTimer()

		if (back) {
			hold()
		} else if (held) {
			held = false
			schedule()
		}
	}

	/**
	 * Stops the preview until the next key press, like when the screensaver shows.
	 */
	fun hold() {
		held = true
		end(fade = true)
	}

	/**
	 * Stops the preview at once and frees the player, before another screen opens. Previews come back with the next
	 * key press.
	 */
	fun stopNow() {
		held = true
		end(fade = false)
		releasePlayer()
	}

	/**
	 * Stops for good, when the home screen pauses.
	 */
	fun close() {
		closed = true
		target = null
		idleJob?.cancel()
		end(fade = false)
		releasePlayer()
	}

	private fun schedule() {
		end(fade = true)

		val target = target ?: return
		if (!mayStart(target.item)) return

		startJob = scope.launch {
			delay(START_DELAY)
			begin(target)
		}
	}

	/**
	 * Whether the preview of [item] may start: previews are on and not held, and the title has a preview.
	 */
	private fun mayStart(item: LookItem): Boolean = !closed && !held && !memory.refused &&
		!memory.isSkipped(item.id) && item.previewPick != null

	private suspend fun begin(target: Target) {
		val session = Session(target)
		this.session = session

		val result = try {
			source.prepare(target.item, random)
		} catch (error: CancellationException) {
			throw error
		} catch (@Suppress("TooGenericExceptionCaught") error: Exception) {
			Timber.w(error, "No preview for %s", target.item.id)
			LookPreviewResult.Unavailable
		}
		if (this.session !== session) return

		when (result) {
			is LookPreviewResult.Ready -> play(session, result.stream)
			LookPreviewResult.Unavailable -> {
				memory.skip(target.item.id)
				this.session = null
			}

			LookPreviewResult.Refused -> {
				memory.refuse()
				this.session = null
			}
		}
	}

	private fun play(session: Session, stream: LookPreviewStream) {
		// The earlier preview may still fade out, it needs the player
		finishEnding()

		val player = player ?: createPlayer().also { player = it }
		session.stream = stream
		_state.value = LookPreviewState(owner = session.target.owner, player = player.player)
		watch(session)
		player.start(stream, session)
	}

	private fun watch(session: Session) {
		stallJob?.cancel()
		stallJob = scope.launch {
			delay(STALL_LIMIT)
			Timber.w("The preview of %s stalled", session.target.item.id)
			fail(session, refused = false)
		}
	}

	private fun fail(session: Session, refused: Boolean) {
		if (this.session !== session) return

		if (refused) memory.refuse()
		else memory.skip(session.target.item.id)
		end(fade = true)
	}

	/**
	 * Ends the preview: after the video faded out with [fade], or at once.
	 */
	private fun end(fade: Boolean) {
		startJob?.cancel()
		startJob = null
		stallJob?.cancel()
		stallJob = null

		val session = session
		if (session != null) {
			this.session = null
			finishEnding()
			ending = session
		}

		if (session != null && fade && _state.value.visible) {
			_state.update { state -> state.copy(visible = false) }
			fadeJob = scope.launch {
				delay(FADE_OUT)
				finishEnding()
			}
		} else if (session != null || !fade) {
			finishEnding()
		}
	}

	private fun finishEnding() {
		fadeJob?.cancel()
		fadeJob = null

		val session = ending ?: return
		ending = null
		// The player stops first, so it asks the server for nothing anymore
		if (session.stream != null) player?.stop()
		_state.value = LookPreviewState()
		stopTranscode(session)
	}

	private fun stopTranscode(session: Session) {
		val stream = session.stream ?: return
		scope.launch {
			try {
				source.stop(stream)
			} catch (error: CancellationException) {
				throw error
			} catch (@Suppress("TooGenericExceptionCaught") error: Exception) {
				Timber.w(error, "Unable to stop the transcode of a preview")
			}
		}
	}

	private fun releasePlayer() {
		player?.release()
		player = null
	}

	private fun restartIdleTimer() {
		idleJob?.cancel()
		idleJob = scope.launch {
			delay(IDLE_LIMIT)
			hold()
		}
	}
}
