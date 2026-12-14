package org.jellyfin.androidtv.ui.playback

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.Locale

class AudioTrackLabelTests : FunSpec({
	fun label(
		language: String?,
		codec: String?,
		profile: String? = null,
		channels: Int? = null,
		title: String? = null,
		locale: Locale = Locale.ENGLISH,
	) = audioTrackLabel(language, codec, profile, channels, null, title, "Unknown", "Mono", "Stereo", locale)

	test("language, channels and format replace a file name") {
		label("hun", "eac3", "Dolby Digital Plus + Dolby Atmos", 6, "Movie.2024.2160p.HUN.DDP5.1.Atmos.mkv") shouldBe
			"Hungarian - 5.1 Dolby Atmos"
	}

	test("the common formats get their usual names") {
		label("eng", "truehd", "Dolby TrueHD + Dolby Atmos", 8) shouldBe "English - 7.1 Dolby Atmos"
		label("eng", "truehd", null, 8) shouldBe "English - 7.1 Dolby TrueHD"
		label("eng", "ac3", null, 6) shouldBe "English - 5.1 Dolby Digital"
		label("eng", "eac3", null, 6) shouldBe "English - 5.1 Dolby Digital Plus"
		label("eng", "dts", "DTS-HD MA", 8) shouldBe "English - 7.1 DTS-HD MA"
		label("eng", "dts", "DTS:X", 8) shouldBe "English - 7.1 DTS:X"
		label("eng", "dts", "DTS", 6) shouldBe "English - 5.1 DTS"
		label("eng", "aac", "LC", 2) shouldBe "English - Stereo AAC"
		label("jpn", "flac", null, 1) shouldBe "Japanese - Mono FLAC"
	}

	test("a technical title is left out, a descriptive one is kept") {
		label("eng", "ac3", null, 6, "English 5.1 AC3") shouldBe "English - 5.1 Dolby Digital"
		label("hun", "ac3", null, 6, "Magyar DD 5.1") shouldBe "Hungarian - 5.1 Dolby Digital"
		label("eng", "aac", null, 2, "Director's Commentary") shouldBe "English - Stereo AAC (Director's Commentary)"
	}

	test("a track without a language says so") {
		label(null, "ac3", null, 6) shouldBe "Unknown - 5.1 Dolby Digital"
		label("und", "aac", null, 2) shouldBe "Unknown - Stereo AAC"
	}

	test("the language name follows the app's language") {
		label("hun", "ac3", null, 6, locale = Locale.forLanguageTag("hu")) shouldBe "Magyar - 5.1 Dolby Digital"
		label("eng", "ac3", null, 6, locale = Locale.forLanguageTag("de")) shouldBe "Englisch - 5.1 Dolby Digital"
	}
})
