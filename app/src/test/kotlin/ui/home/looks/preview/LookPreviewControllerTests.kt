@file:OptIn(ExperimentalCoroutinesApi::class)

package org.jellyfin.androidtv.ui.home.looks.preview

import androidx.media3.common.Player
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private class FakeSource : LookPreviewSource {
	var result: (LookItem) -> LookPreviewResult = { item -> LookPreviewResult.Ready(stream(item)) }
	val prepared = mutableListOf<LookItem>()
	val stopped = mutableListOf<LookPreviewStream>()

	override suspend fun prepare(item: LookItem, random: Random): LookPreviewResult {
		prepared += item
		return result(item)
	}

	override suspend fun stop(stream: LookPreviewStream) {
		stopped += stream
	}

	companion object {
		fun stream(item: LookItem) = LookPreviewStream(
			url = "https://server.test/videos/${item.id}/master.m3u8",
			playSessionId = "session-${item.id}",
			clip = LookPreviewClip(start = 10.minutes, end = 10.minutes + 30.seconds),
		)
	}
}

private class FakePlayer : LookPreviewPlayer {
	override val player: Player? = null
	val started = mutableListOf<LookPreviewStream>()
	var events: LookPreviewPlayer.Events? = null
	var stops = 0
	var released = false

	override fun start(stream: LookPreviewStream, events: LookPreviewPlayer.Events) {
		started += stream
		this.events = events
	}

	override fun stop() {
		stops++
	}

	override fun release() {
		released = true
	}
}

private fun movie(name: String) = LookItem(id = UUID.randomUUID(), kind = BaseItemKind.MOVIE, name = name)

private fun TestScope.advance(duration: Duration) {
	advanceTimeBy(duration)
	runCurrent()
}

class LookPreviewControllerTests : FunSpec({
	val movieA = movie("A")
	val movieB = movie("B")
	val ownerA = Any()
	val ownerB = Any()

	/**
	 * Runs [block] with a controller on the test's virtual time.
	 */
	fun withController(
		block: suspend TestScope.(LookPreviewController, FakeSource, FakePlayer, LookPreviewMemory) -> Unit,
	) = runTest {
		val source = FakeSource()
		val player = FakePlayer()
		val memory = LookPreviewMemory()
		val controller = LookPreviewController(backgroundScope, source, memory, createPlayer = { player }, Random(1))
		block(controller, source, player, memory)
	}

	test("A preview starts when focus rested on a title for 2 seconds, and shows from its first frame") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds - 1.milliseconds)
			source.prepared.shouldBeEmpty()

			advance(1.milliseconds)
			source.prepared shouldContainExactly listOf(movieA)
			player.started shouldContainExactly listOf(FakeSource.stream(movieA))
			controller.state.value.owner shouldBeSameInstanceAs ownerA
			controller.state.value.visible shouldBe false

			player.events?.onFirstFrame()
			controller.state.value.visible shouldBe true
		}
	}

	test("Moving on before 2 seconds starts the countdown again, for the new title") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(1.5.seconds)
			controller.focus(movieB, ownerB)
			advance(1.5.seconds)
			source.prepared.shouldBeEmpty()

			advance(0.5.seconds)
			source.prepared shouldContainExactly listOf(movieB)
			player.started shouldContainExactly listOf(FakeSource.stream(movieB))
		}
	}

	test("Focus that stays on the same title doesn't start the countdown again") {
		withController { controller, source, _, _ ->
			controller.focus(movieA, ownerA)
			advance(1.5.seconds)
			controller.focus(movieA, ownerA)
			advance(0.5.seconds)
			source.prepared shouldContainExactly listOf(movieA)
		}
	}

	test("When focus leaves, the video fades out, then the player and the server's transcode stop") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			controller.unfocus(ownerA)
			controller.state.value.visible shouldBe false
			controller.state.value.owner shouldBeSameInstanceAs ownerA
			player.stops shouldBe 0

			advance(LookPreviewController.FADE_OUT)
			player.stops shouldBe 1
			controller.state.value shouldBe LookPreviewState()
			source.stopped shouldContainExactly listOf(FakeSource.stream(movieA))
			player.released shouldBe false
		}
	}

	test("Leaving a title that isn't the previewed one changes nothing") {
		withController { controller, _, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			controller.unfocus(ownerB)
			advance(1.seconds)
			controller.state.value.visible shouldBe true
			player.stops shouldBe 0
		}
	}

	test("The transcode stops as soon as the whole clip is in memory, and again when the preview ends") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			player.events?.onBuffered()
			advance(1.milliseconds)
			source.stopped shouldContainExactly listOf(FakeSource.stream(movieA))
			controller.state.value.visible shouldBe true

			controller.unfocus(ownerA)
			advance(LookPreviewController.FADE_OUT)
			source.stopped shouldHaveSize 2
		}
	}

	test("The video fades out before the clip starts over, and shows again with the first frame after it") {
		withController { controller, _, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			player.events?.onLoopEnd()
			controller.state.value.visible shouldBe false
			player.events?.onBuffering(true)
			player.events?.onBuffering(false)
			player.events?.onFirstFrame()
			controller.state.value.visible shouldBe true
			player.stops shouldBe 0
		}
	}

	test("Back stops the preview until the next key press") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			controller.onKey(back = true)
			advance(LookPreviewController.FADE_OUT)
			player.stops shouldBe 1

			// Focus that moves after Back doesn't bring the preview back
			controller.focus(movieB, ownerB)
			advance(10.seconds)
			source.prepared shouldContainExactly listOf(movieA)

			controller.onKey(back = false)
			advance(2.seconds)
			source.prepared shouldContainExactly listOf(movieA, movieB)
		}
	}

	test("The screensaver stops the preview until the next key press") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			controller.hold()
			advance(LookPreviewController.FADE_OUT)
			player.stops shouldBe 1
			advance(1.minutes)
			source.prepared shouldHaveSize 1

			controller.onKey(back = false)
			advance(2.seconds)
			source.prepared shouldContainExactly listOf(movieA, movieA)
		}
	}

	test("Before another screen opens, the preview stops at once and frees the player") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			controller.stopNow()
			player.stops shouldBe 1
			player.released shouldBe true
			controller.state.value shouldBe LookPreviewState()
			advance(1.milliseconds)
			source.stopped shouldContainExactly listOf(FakeSource.stream(movieA))
		}
	}

	test("Opening another screen during the countdown starts nothing") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(1.seconds)
			controller.stopNow()
			advance(10.seconds)

			source.prepared.shouldBeEmpty()
			player.started.shouldBeEmpty()
		}
	}

	test("After 5 minutes without a key press the preview stops, and the next key press brings it back") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			// A key press starts the 5 minutes again
			advance(4.minutes)
			controller.onKey(back = false)
			advance(4.minutes)
			controller.state.value.visible shouldBe true

			advance(1.minutes)
			controller.state.value.visible shouldBe false
			advance(LookPreviewController.FADE_OUT)
			player.stops shouldBe 1

			controller.onKey(back = false)
			advance(2.seconds)
			source.prepared shouldContainExactly listOf(movieA, movieA)
		}
	}

	test("A preview that fails shows the picture again, and its title isn't tried again") {
		withController { controller, source, player, memory ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			player.events?.onError(refused = false)
			advance(LookPreviewController.FADE_OUT)
			player.stops shouldBe 1
			controller.state.value shouldBe LookPreviewState()
			memory.isSkipped(movieA.id) shouldBe true

			controller.focus(movieB, ownerB)
			controller.focus(movieA, ownerA)
			advance(10.seconds)
			source.prepared shouldContainExactly listOf(movieA)
		}
	}

	test("A preview that waits too long for its video fails") {
		withController { controller, _, player, memory ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onBuffering(true)

			advance(LookPreviewController.STALL_LIMIT)
			player.stops shouldBe 1
			memory.isSkipped(movieA.id) shouldBe true
		}
	}

	test("Waiting for more of the clip while it plays is no failure") {
		withController { controller, _, player, memory ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onBuffering(true)
			player.events?.onBuffering(false)
			player.events?.onFirstFrame()

			player.events?.onBuffering(true)
			advance(10.seconds)
			player.events?.onBuffering(false)
			advance(LookPreviewController.STALL_LIMIT)

			player.stops shouldBe 0
			memory.isSkipped(movieA.id) shouldBe false
		}
	}

	test("A title without a preview isn't asked for again") {
		withController { controller, source, player, memory ->
			source.result = { LookPreviewResult.Unavailable }
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			memory.isSkipped(movieA.id) shouldBe true

			controller.focus(movieB, ownerB)
			controller.focus(movieA, ownerA)
			advance(10.seconds)
			source.prepared shouldContainExactly listOf(movieA)
			player.started.shouldBeEmpty()
		}
	}

	test("When the server refuses previews, they stay off") {
		withController { controller, source, player, memory ->
			source.result = { LookPreviewResult.Refused }
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			memory.refused shouldBe true

			controller.focus(movieB, ownerB)
			advance(10.seconds)
			source.prepared shouldContainExactly listOf(movieA)
			player.started.shouldBeEmpty()
		}
	}

	test("When the server refuses the stream while it plays, previews stay off") {
		withController { controller, source, player, memory ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)

			player.events?.onError(refused = true)
			advance(LookPreviewController.FADE_OUT)
			memory.refused shouldBe true

			controller.focus(movieB, ownerB)
			advance(10.seconds)
			source.prepared shouldContainExactly listOf(movieA)
		}
	}

	test("An error while asking for the stream shows the picture") {
		withController { controller, source, player, memory ->
			source.result = { error("No connection") }
			controller.focus(movieA, ownerA)
			advance(2.seconds)

			memory.isSkipped(movieA.id) shouldBe true
			player.started.shouldBeEmpty()
			controller.state.value.owner.shouldBeNull()
		}
	}

	test("Closed, the controller frees the player and starts nothing anymore") {
		withController { controller, source, player, _ ->
			controller.focus(movieA, ownerA)
			advance(2.seconds)
			player.events?.onFirstFrame()

			controller.close()
			player.stops shouldBe 1
			player.released shouldBe true
			controller.state.value shouldBe LookPreviewState()

			controller.onKey(back = false)
			controller.focus(movieB, ownerB)
			advance(10.seconds)
			source.prepared shouldContainExactly listOf(movieA)
		}
	}
})
