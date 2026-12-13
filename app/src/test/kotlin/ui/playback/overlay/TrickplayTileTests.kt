package org.jellyfin.androidtv.ui.playback.overlay

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TrickplayTileTests : FunSpec({
	// 10 x 10 thumbnails of 320 x 180 per tile image, one every 10 seconds
	fun tileAt(positionMs: Long) = trickplayTile(
		positionMs = positionMs,
		interval = 10_000,
		columns = 10,
		rows = 10,
		width = 320,
		height = 180,
	)

	test("the start is the first thumbnail of the first image") {
		tileAt(0) shouldBe TrickplayTile(index = 0, x = 0, y = 0)
	}

	test("a moment between two thumbnails shows the earlier one") {
		tileAt(19_999) shouldBe TrickplayTile(index = 0, x = 320, y = 0)
	}

	test("the 11th thumbnail starts the second row") {
		tileAt(100_000) shouldBe TrickplayTile(index = 0, x = 0, y = 180)
	}

	test("the 101st thumbnail is the first of the second image") {
		tileAt(1_000_000) shouldBe TrickplayTile(index = 1, x = 0, y = 0)
	}

	test("the last thumbnail of an image is at its bottom right") {
		tileAt(990_000) shouldBe TrickplayTile(index = 0, x = 2880, y = 1620)
	}

	test("a position before the start shows the first thumbnail") {
		tileAt(-5_000) shouldBe TrickplayTile(index = 0, x = 0, y = 0)
	}
})
