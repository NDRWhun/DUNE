package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.runtime.saveable.SaverScope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class NocturneFocusTests : FunSpec({
	val sections = listOf("hero", "RECOMMENDED", "CONTINUE_WATCHING", "NEXT_UP")

	test("Focus goes back to the section that had it, also when it moved") {
		nocturneFocusIndex(sections, "CONTINUE_WATCHING", index = 2) shouldBe 2
		nocturneFocusIndex(sections - "hero", "CONTINUE_WATCHING", index = 2) shouldBe 1
	}

	test("When the section with focus went away, the one in its place gets focus") {
		nocturneFocusIndex(sections - "CONTINUE_WATCHING", "CONTINUE_WATCHING", index = 2) shouldBe 2
		nocturneFocusIndex(sections - "NEXT_UP", "NEXT_UP", index = 3) shouldBe 2
		nocturneFocusIndex(listOf("RECOMMENDED"), "NEXT_UP", index = 3) shouldBe 0
	}

	test("Before anything had focus the first one gets it, and nothing in an empty list") {
		nocturneFocusIndex(sections, null, index = 0) shouldBe 0
		nocturneFocusIndex(emptyList(), "NEXT_UP", index = 3) shouldBe null
	}

	test("Every row keeps its own tile, and the saved state keeps them all") {
		val focus = NocturneFocus()
		focus.onSectionFocused("CONTINUE_WATCHING", 2)
		focus.onTileFocused("CONTINUE_WATCHING", "c", 2)
		focus.onTileFocused("genre:Comedy", "y", 1)

		val saved = with(NocturneFocus.Saver) { SaverScope { true }.save(focus) }
		val restored = checkNotNull(NocturneFocus.Saver.restore(checkNotNull(saved)))

		restored.section shouldBe "CONTINUE_WATCHING"
		restored.sectionIndex(sections) shouldBe 2
		restored.tileIndex("CONTINUE_WATCHING", listOf("a", "b", "c", "d")) shouldBe 2
		restored.tileIndex("CONTINUE_WATCHING", listOf("a", "b", "d")) shouldBe 2
		restored.tileIndex("genre:Comedy", listOf("x", "y")) shouldBe 1
		restored.tileIndex("NEXT_UP", listOf("e", "f")) shouldBe 0
	}
})
