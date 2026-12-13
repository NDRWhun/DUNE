package org.jellyfin.androidtv.ui.playback.stillwatching

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.preference.constant.StillWatchingBehavior
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * A tracker with a clock that only moves when the test says so.
 */
private class TrackerFixture {
	var now = 0L
	val tracker = StillWatchingTracker(clock = { now })

	fun wait(duration: Duration) {
		now += duration.inWholeMilliseconds
	}

	/**
	 * Plays an item from start to end without a key press.
	 */
	fun play(length: Duration, type: BaseItemKind = BaseItemKind.EPISODE) {
		val id = UUID.randomUUID()
		tracker.notifyItemStarted(id)
		wait(length)
		tracker.notifyItemCompleted(id, type)
	}
}

class StillWatchingTrackerTests : FunSpec({
	val enabledBehaviors = StillWatchingBehavior.entries.filter { it.enabled }

	test("Disabled never asks") {
		val fixture = TrackerFixture()
		fixture.tracker.notifyQueueStarted()
		repeat(10) { fixture.play(60.minutes) }

		fixture.tracker.shouldAsk(StillWatchingBehavior.DISABLED) shouldBe false
	}

	test("Asks after the number of episodes of each setting") {
		for (behavior in enabledBehaviors) {
			val fixture = TrackerFixture()
			fixture.tracker.notifyQueueStarted()

			repeat(behavior.episodeCount - 1) { fixture.play(1.minutes) }
			fixture.tracker.shouldAsk(behavior) shouldBe false

			fixture.play(1.minutes)
			fixture.tracker.shouldAsk(behavior) shouldBe true
		}
	}

	test("Asks after the time of each setting") {
		for (behavior in enabledBehaviors) {
			val fixture = TrackerFixture()
			fixture.tracker.notifyQueueStarted()

			fixture.play(behavior.minDuration - 1.seconds)
			fixture.tracker.shouldAsk(behavior) shouldBe false

			fixture.wait(1.seconds)
			fixture.tracker.shouldAsk(behavior) shouldBe true
		}
	}

	test("A key press starts the count again") {
		val fixture = TrackerFixture()
		fixture.tracker.notifyQueueStarted()
		repeat(2) { fixture.play(20.minutes) }

		fixture.tracker.notifyInteraction()
		repeat(2) { fixture.play(20.minutes) }
		fixture.tracker.shouldAsk(StillWatchingBehavior.DEFAULT) shouldBe false

		fixture.play(20.minutes)
		fixture.tracker.shouldAsk(StillWatchingBehavior.DEFAULT) shouldBe true
	}

	test("Time counts from the last key press") {
		val fixture = TrackerFixture()
		fixture.tracker.notifyQueueStarted()
		fixture.play(45.minutes)
		fixture.wait(1.minutes)
		fixture.tracker.notifyInteraction()

		fixture.play(45.minutes)
		fixture.tracker.shouldAsk(StillWatchingBehavior.DEFAULT) shouldBe false

		fixture.play(45.minutes)
		fixture.tracker.shouldAsk(StillWatchingBehavior.DEFAULT) shouldBe true
	}

	test("An episode with a key press while it played does not count") {
		val fixture = TrackerFixture()
		fixture.tracker.notifyQueueStarted()

		val id = UUID.randomUUID()
		fixture.tracker.notifyItemStarted(id)
		fixture.wait(10.minutes)
		fixture.tracker.notifyInteraction()
		fixture.wait(10.minutes)
		fixture.tracker.notifyItemCompleted(id, BaseItemKind.EPISODE)

		repeat(2) { fixture.play(20.minutes) }
		fixture.tracker.shouldAsk(StillWatchingBehavior.DEFAULT) shouldBe false

		fixture.play(20.minutes)
		fixture.tracker.shouldAsk(StillWatchingBehavior.DEFAULT) shouldBe true
	}

	test("Restarting the same episode keeps its start time") {
		val fixture = TrackerFixture()
		fixture.tracker.notifyQueueStarted()

		// A key press while it played still counts after the stream restarted
		val interrupted = UUID.randomUUID()
		fixture.tracker.notifyItemStarted(interrupted)
		fixture.wait(10.minutes)
		fixture.tracker.notifyInteraction()
		fixture.tracker.notifyItemStarted(interrupted)
		fixture.wait(10.minutes)
		fixture.tracker.notifyItemCompleted(interrupted, BaseItemKind.EPISODE)

		// A restart after an error, without a key press, still counts as one episode
		val retried = UUID.randomUUID()
		fixture.tracker.notifyItemStarted(retried)
		fixture.wait(10.minutes)
		fixture.tracker.notifyItemStarted(retried)
		fixture.wait(10.minutes)
		fixture.tracker.notifyItemCompleted(retried, BaseItemKind.EPISODE)

		fixture.play(20.minutes)
		fixture.tracker.shouldAsk(StillWatchingBehavior.SHORT) shouldBe true
		fixture.tracker.shouldAsk(StillWatchingBehavior.DEFAULT) shouldBe false
	}

	test("A new queue starts the count again") {
		val fixture = TrackerFixture()
		fixture.tracker.notifyQueueStarted()
		repeat(2) { fixture.play(20.minutes) }

		fixture.tracker.notifyQueueStarted()
		repeat(2) { fixture.play(20.minutes) }
		fixture.tracker.shouldAsk(StillWatchingBehavior.DEFAULT) shouldBe false
	}

	test("Movies and other videos are not counted as episodes") {
		val fixture = TrackerFixture()
		fixture.tracker.notifyQueueStarted()
		repeat(5) { fixture.play(5.minutes, BaseItemKind.MOVIE) }
		repeat(5) { fixture.play(5.minutes, BaseItemKind.VIDEO) }

		fixture.tracker.shouldAsk(StillWatchingBehavior.SHORT) shouldBe false
	}

	test("Only the episode that started is counted when it completes") {
		val fixture = TrackerFixture()
		fixture.tracker.notifyQueueStarted()
		fixture.tracker.notifyItemStarted(UUID.randomUUID())
		fixture.wait(20.minutes)
		fixture.tracker.notifyItemCompleted(UUID.randomUUID(), BaseItemKind.EPISODE)
		fixture.play(20.minutes)

		fixture.tracker.shouldAsk(StillWatchingBehavior.SHORT) shouldBe false
	}
})
