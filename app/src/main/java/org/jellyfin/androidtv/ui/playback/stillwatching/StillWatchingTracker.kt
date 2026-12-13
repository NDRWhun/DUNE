package org.jellyfin.androidtv.ui.playback.stillwatching

import android.os.SystemClock
import org.jellyfin.androidtv.preference.constant.StillWatchingBehavior
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

/**
 * Decides when to ask "Are you still watching?" before the next episode: after a number of episodes that played from
 * start to end, or after some time, without a key press on the remote. A key press starts the count again.
 *
 * Time is measured with [clock] (milliseconds) since the last key press or the start of the queue, so pausing or
 * skipping, which take a key press, also start it again.
 */
class StillWatchingTracker(
	private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
	// When a key was last pressed or the queue started
	private var lastInteraction = clock()

	// Episodes that played from start to end since then
	private var episodesWatched = 0

	// The item that is playing and when it started
	private var currentItemId: UUID? = null
	private var currentItemStart = 0L

	/**
	 * A key was pressed (or the screen touched).
	 */
	fun notifyInteraction() {
		lastInteraction = clock()
		episodesWatched = 0
	}

	/**
	 * A new playback queue starts, from this TV or from another device.
	 */
	fun notifyQueueStarted() {
		notifyInteraction()
		currentItemId = null
	}

	/**
	 * An item started to play. Restarting the same item, for another stream or after an error, keeps its start time.
	 */
	fun notifyItemStarted(itemId: UUID) {
		if (itemId == currentItemId) return

		currentItemId = itemId
		currentItemStart = clock()
	}

	/**
	 * An item played to its end. It counts when it is an episode and no key was pressed since it started.
	 */
	fun notifyItemCompleted(itemId: UUID, type: BaseItemKind) {
		if (type == BaseItemKind.EPISODE && itemId == currentItemId && currentItemStart >= lastInteraction) {
			episodesWatched++
		}

		currentItemId = null
	}

	/**
	 * Whether to ask "Are you still watching?" before the next episode.
	 */
	fun shouldAsk(behavior: StillWatchingBehavior): Boolean {
		if (!behavior.enabled) return false

		return episodesWatched >= behavior.episodeCount ||
			clock() - lastInteraction >= behavior.minDuration.inWholeMilliseconds
	}
}
