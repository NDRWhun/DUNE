package org.jellyfin.androidtv.ui.home.looks.preview

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.longs.shouldBeGreaterThanOrEqual
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.util.UUID
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * A Random whose doubles are always [value].
 */
private class FixedRandom(private val value: Double) : Random() {
	override fun nextBits(bitCount: Int): Int = 0
	override fun nextDouble(): Double = value
}

private const val TICKS_PER_SECOND = 10_000_000L

private fun video(runtime: Duration?, resume: Duration? = null): BaseItemDto {
	val id = UUID.randomUUID()
	return BaseItemDto(
		id = id,
		type = BaseItemKind.MOVIE,
		runTimeTicks = runtime?.let { it.inWholeSeconds * TICKS_PER_SECOND },
		userData = UserItemDataDto(
			playbackPositionTicks = (resume?.inWholeSeconds ?: 0) * TICKS_PER_SECOND,
			playCount = 0,
			isFavorite = false,
			played = false,
			key = "key",
			itemId = id,
		),
	)
}

private fun season(number: Int?) = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.SEASON, indexNumber = number)

class LookPreviewClipTests : FunSpec({
	test("A video that wasn't started plays 30 seconds from between 10% and 50% of its runtime") {
		val runtime = 100.minutes

		val first = lookPreviewClip(runtime, resume = null, FixedRandom(0.0)).shouldNotBeNull()
		first.start.inWholeSeconds shouldBe 10.minutes.inWholeSeconds
		first.length shouldBe 30.seconds

		val last = lookPreviewClip(runtime, resume = null, FixedRandom(0.999_999)).shouldNotBeNull()
		last.start.inWholeSeconds shouldBe 50.minutes.inWholeSeconds - 1
		last.length shouldBe 30.seconds
	}

	test("Every preview of a video that wasn't started picks a new point, always within the bounds") {
		val random = Random(42)
		val runtime = 90.minutes
		val starts = List(1_000) { lookPreviewClip(runtime, resume = null, random).shouldNotBeNull() }

		for (clip in starts) {
			clip.start.inWholeMilliseconds shouldBeGreaterThanOrEqual (runtime * 0.1).inWholeMilliseconds
			clip.start.inWholeMilliseconds shouldBeLessThan (runtime * 0.5).inWholeMilliseconds
			clip.length shouldBe 30.seconds
		}
		starts.map { it.start }.toSet().size shouldBe starts.size
	}

	test("A video in progress plays the 30 seconds before where it was left") {
		lookPreviewClip(100.minutes, resume = 42.minutes, FixedRandom(0.0)) shouldBe
			LookPreviewClip(start = 41.minutes + 30.seconds, end = 42.minutes)
		lookPreviewClip(100.minutes, resume = 60.seconds, FixedRandom(0.0)) shouldBe
			LookPreviewClip(start = 30.seconds, end = 60.seconds)
	}

	test("A video left in its first minute counts as not started") {
		val clip = lookPreviewClip(100.minutes, resume = 59.seconds, FixedRandom(0.0)).shouldNotBeNull()
		clip.start.inWholeSeconds shouldBe 10.minutes.inWholeSeconds
	}

	test("A video left near its end, in the credits, or after it plays from a random point") {
		lookPreviewClip(100.minutes, resume = 84.minutes, FixedRandom(0.0)) shouldBe
			LookPreviewClip(start = 83.minutes + 30.seconds, end = 84.minutes)
		for (resume in listOf(85.minutes, 97.minutes, 120.minutes)) {
			lookPreviewClip(100.minutes, resume = resume, FixedRandom(0.0)).shouldNotBeNull()
				.start.inWholeSeconds shouldBe 10.minutes.inWholeSeconds
		}
	}

	test("No preview without a runtime, or shorter than 5 minutes") {
		lookPreviewClip(runtime = null, resume = null, FixedRandom(0.5)).shouldBeNull()
		lookPreviewClip(runtime = 5.minutes - 1.seconds, resume = null, FixedRandom(0.5)).shouldBeNull()
		lookPreviewClip(runtime = 5.minutes, resume = null, FixedRandom(0.5)).shouldNotBeNull()
	}

	test("The runtime and resume point come from the item") {
		lookPreviewClip(video(runtime = 100.minutes, resume = 42.minutes), FixedRandom(0.0)) shouldBe
			LookPreviewClip(start = 41.minutes + 30.seconds, end = 42.minutes)
		lookPreviewClip(video(runtime = 100.minutes), FixedRandom(0.0)).shouldNotBeNull().start.inWholeSeconds shouldBe
			10.minutes.inWholeSeconds
		lookPreviewClip(video(runtime = null), FixedRandom(0.0)).shouldBeNull()
		lookPreviewClip(video(runtime = 4.minutes), FixedRandom(0.0)).shouldBeNull()
	}

	test("Movies and episodes preview themselves, series and seasons an episode, and nothing else has a preview") {
		fun pick(kind: BaseItemKind) = LookItem(id = UUID.randomUUID(), kind = kind, name = "Title").previewPick

		pick(BaseItemKind.MOVIE) shouldBe LookPreviewPick.ITSELF
		pick(BaseItemKind.EPISODE) shouldBe LookPreviewPick.ITSELF
		pick(BaseItemKind.SERIES) shouldBe LookPreviewPick.FIRST_REGULAR_EPISODE
		pick(BaseItemKind.SEASON) shouldBe LookPreviewPick.FIRST_EPISODE

		for (kind in listOf(
			BaseItemKind.TV_CHANNEL,
			BaseItemKind.TV_PROGRAM,
			BaseItemKind.LIVE_TV_PROGRAM,
			BaseItemKind.RECORDING,
			BaseItemKind.AUDIO,
			BaseItemKind.MUSIC_ALBUM,
			BaseItemKind.PHOTO,
			BaseItemKind.BOX_SET,
			BaseItemKind.COLLECTION_FOLDER,
			BaseItemKind.TRAILER,
		)) {
			pick(kind).shouldBeNull()
		}
	}

	test("A series previews its first regular season, never the specials") {
		val specials = season(0)
		val first = season(1)
		val second = season(2)

		firstRegularSeason(listOf(specials, second, first)) shouldBe first
		firstRegularSeason(listOf(second, specials)) shouldBe second
		firstRegularSeason(listOf(specials)).shouldBeNull()
		firstRegularSeason(emptyList()).shouldBeNull()
	}

	test("Seasons without a number come after the numbered ones") {
		val unnumbered = season(null)
		val third = season(3)

		firstRegularSeason(listOf(unnumbered, third)) shouldBe third
		firstRegularSeason(listOf(unnumbered)) shouldBe unnumbered
	}
})
