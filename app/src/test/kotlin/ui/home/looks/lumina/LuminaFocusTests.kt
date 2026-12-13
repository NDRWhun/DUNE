package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.runtime.saveable.SaverScope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe

class LuminaFocusTests : FunSpec({
	test("A row starts at its first tile, then comes back to the tile that had focus last in it") {
		val focus = LuminaFocus()
		focus.rowTile("row", first = "row/a") shouldBe "row/a"

		focus.onTileFocused("row", "row/c")
		focus.rowTile("row", first = "row/a") shouldBe "row/c"
		focus.rowTile("other", first = "other/a") shouldBe "other/a"
		focus.area shouldBe LuminaArea.ROWS
		focus.lastTile shouldBe "row/c"
	}

	test("Where focus was in the page and in each row is saved and restored") {
		val focus = LuminaFocus()
		focus.onTileFocused("row 1", "row 1/d")
		focus.onTileFocused("row 2", "row 2/a")
		focus.onTileFocused("row 1", "row 1/e")

		val saved = with(LuminaFocus.Saver) { SaverScope { true }.save(focus) }.shouldNotBeNull()
		val restored = LuminaFocus.Saver.restore(saved).shouldNotBeNull()

		restored.area shouldBe LuminaArea.ROWS
		restored.lastTile shouldBe "row 1/e"
		restored.rowTile("row 1", first = "row 1/a") shouldBe "row 1/e"
		restored.rowTile("row 2", first = "row 2/b") shouldBe "row 2/a"
		restored.rowTile("row 3", first = "row 3/a") shouldBe "row 3/a"
	}

	test("Focus in the hero is restored without any row") {
		val saved = with(LuminaFocus.Saver) { SaverScope { true }.save(LuminaFocus()) }.shouldNotBeNull()
		val restored = LuminaFocus.Saver.restore(saved).shouldNotBeNull()

		restored.area shouldBe LuminaArea.HERO
		restored.lastTile shouldBe null
		restored.rowTile("row", first = "row/a") shouldBe "row/a"
	}
})
