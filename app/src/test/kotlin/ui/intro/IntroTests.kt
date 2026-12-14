package org.jellyfin.androidtv.ui.intro

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class IntroTests : FunSpec({
	fun item(type: BaseItemKind) = BaseItemDto(id = UUID.randomUUID(), type = type)

	test("The intro plays before a movie or an episode when the setting is on") {
		shouldPlayIntro(enabled = true, items = listOf(item(BaseItemKind.MOVIE)), start = 0) shouldBe true
		shouldPlayIntro(enabled = true, items = listOf(item(BaseItemKind.EPISODE)), start = 0) shouldBe true
	}

	test("The intro never plays when the setting is off") {
		shouldPlayIntro(enabled = false, items = listOf(item(BaseItemKind.MOVIE)), start = 0) shouldBe false
		shouldPlayIntro(enabled = false, items = listOf(item(BaseItemKind.EPISODE)), start = 0) shouldBe false
	}

	test("Trailers, other videos, music and Live TV play without the intro") {
		listOf(
			BaseItemKind.TRAILER,
			BaseItemKind.VIDEO,
			BaseItemKind.MUSIC_VIDEO,
			BaseItemKind.AUDIO,
			BaseItemKind.TV_CHANNEL,
			BaseItemKind.PROGRAM,
			BaseItemKind.RECORDING,
		).forEach { type ->
			shouldPlayIntro(enabled = true, items = listOf(item(type)), start = 0) shouldBe false
		}
		val trailers = listOf(item(BaseItemKind.TRAILER), item(BaseItemKind.TRAILER))
		shouldPlayIntro(enabled = true, items = trailers, start = 0) shouldBe false
	}

	test("The pre-roll trailers of cinema mode come after the intro") {
		val items = listOf(item(BaseItemKind.TRAILER), item(BaseItemKind.TRAILER), item(BaseItemKind.MOVIE))
		shouldPlayIntro(enabled = true, items = items, start = 0) shouldBe true
	}

	test("The item playback starts at decides, not the first of the list") {
		val items = listOf(item(BaseItemKind.AUDIO), item(BaseItemKind.EPISODE), item(BaseItemKind.EPISODE))
		shouldPlayIntro(enabled = true, items = items, start = 1) shouldBe true

		val mixed = listOf(item(BaseItemKind.EPISODE), item(BaseItemKind.VIDEO))
		shouldPlayIntro(enabled = true, items = mixed, start = 1) shouldBe false
	}

	test("An empty request or a start outside of it plays no intro") {
		shouldPlayIntro(enabled = true, items = emptyList(), start = 0) shouldBe false
		shouldPlayIntro(enabled = true, items = listOf(item(BaseItemKind.MOVIE)), start = 1) shouldBe false
		shouldPlayIntro(enabled = true, items = listOf(item(BaseItemKind.MOVIE)), start = -1) shouldBe true
	}

	test("The intro plays when the app opens only when the setting is on, the first time after the start") {
		shouldPlayIntroOnStart(enabled = true, firstStart = true, restored = false, opensContent = false) shouldBe true
		shouldPlayIntroOnStart(enabled = false, firstStart = true, restored = false, opensContent = false) shouldBe false
		shouldPlayIntroOnStart(enabled = true, firstStart = false, restored = false, opensContent = false) shouldBe false
	}

	test("The intro doesn't play when the app opens restored or to show something") {
		shouldPlayIntroOnStart(enabled = true, firstStart = true, restored = true, opensContent = false) shouldBe false
		shouldPlayIntroOnStart(enabled = true, firstStart = true, restored = false, opensContent = true) shouldBe false
	}

	test("The first start is only taken once") {
		StartupIntro.takeFirstStart()
		StartupIntro.takeFirstStart() shouldBe false
	}
})
