package org.jellyfin.androidtv.ui.playback.overlay.look

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.sdk.model.api.BaseItemKind

class PlayerLookTests : FunSpec({
	test("the Classic look keeps the original controls") {
		playerLook(HomeStyle.CLASSIC, BaseItemKind.EPISODE) shouldBe null
		playerLook(HomeStyle.CLASSIC, BaseItemKind.MOVIE) shouldBe null
	}

	test("the other looks style the controls of movies and episodes") {
		playerLook(HomeStyle.EMBER, BaseItemKind.EPISODE) shouldBe HomeStyle.EMBER
		playerLook(HomeStyle.LUMINA, BaseItemKind.MOVIE) shouldBe HomeStyle.LUMINA
		playerLook(HomeStyle.NOCTURNE, BaseItemKind.VIDEO) shouldBe HomeStyle.NOCTURNE
		playerLook(HomeStyle.NOCTURNE, null) shouldBe HomeStyle.NOCTURNE
	}

	test("Live TV keeps the original controls in every look") {
		HomeStyle.entries.forEach { style ->
			playerLook(style, BaseItemKind.TV_CHANNEL) shouldBe null
		}
	}

	test("times under an hour have minutes and seconds") {
		formatPlayerTime(0) shouldBe "0:00"
		formatPlayerTime(59_999) shouldBe "0:59"
		formatPlayerTime(724_000) shouldBe "12:04"
		formatPlayerTime(2_533_000) shouldBe "42:13"
	}

	test("times from an hour on have hours") {
		formatPlayerTime(3_600_000) shouldBe "1:00:00"
		formatPlayerTime(3_723_000) shouldBe "1:02:03"
	}

	test("times can always show the hours") {
		formatPlayerTime(724_000, withHours = true) shouldBe "0:12:04"
	}

	test("a time before the start is zero") {
		formatPlayerTime(-1_000) shouldBe "0:00"
	}

	test("the remaining time is never negative") {
		remainingMillis(positionMillis = 724_000, durationMillis = 2_640_000) shouldBe 1_916_000
		remainingMillis(positionMillis = 3_000, durationMillis = 2_000) shouldBe 0
	}

	fun label(season: Int?, episode: Int?, separator: String) = playerEpisodeLabel(
		seasonNumber = season,
		episodeNumber = episode,
		separator = separator,
		season = { "S$it" },
		episode = { "E$it" },
	)

	test("the episode label has the season and the episode") {
		label(1, 3, ":") shouldBe "S1:E3"
		label(1, 3, " ") shouldBe "S1 E3"
	}

	test("a missing number is left out of the episode label") {
		label(null, 3, ":") shouldBe "E3"
		label(2, null, ":") shouldBe "S2"
		label(null, null, ":") shouldBe null
	}

	fun line(label: String?, name: String?) = playerEpisodeLine(label, name) { l, n -> "$l “$n”" }

	test("the episode line puts the label and the name together") {
		line("S1:E3", "The Long Crossing") shouldBe "S1:E3 “The Long Crossing”"
	}

	test("the episode line without a name or a label is the other one") {
		line("S1:E3", null) shouldBe "S1:E3"
		line("S1:E3", " ") shouldBe "S1:E3"
		line(null, "The Long Crossing") shouldBe "The Long Crossing"
		line(null, null) shouldBe null
	}

	test("speeds leave out the zeros at the end") {
		formatPlayerSpeed(0.25f) shouldBe "0.25×"
		formatPlayerSpeed(0.5f) shouldBe "0.5×"
		formatPlayerSpeed(1f) shouldBe "1×"
		formatPlayerSpeed(1.75f) shouldBe "1.75×"
		formatPlayerSpeed(2f) shouldBe "2×"
	}
})
