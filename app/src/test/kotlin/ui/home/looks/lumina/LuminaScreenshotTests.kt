package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.ui.input.key.Key
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class LuminaScreenshotTests : LookScreenshotTest() {
	/**
	 * The hero of "For you" with PLAY focused.
	 */
	@Test
	fun defaultState() = capture("lumina_default") {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Left from PLAY opens the rail with labels, focus on Home.
	 */
	@Test
	fun railExpanded() = capture("lumina_rail_expanded", prepare = { press(Key.DirectionLeft) }) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Down from the hero focuses the first row, which moves up to the top.
	 */
	@Test
	fun rowFocused() = capture("lumina_row_focused", prepare = { press(Key.DirectionDown) }) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Further along the first row, which scrolls to show the focused tile.
	 */
	@Test
	fun focusMoved() = capture(
		name = "lumina_focus_moved",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionRight, times = 3)
		},
	) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Up from the first row goes back to PLAY, with the page back at the top: the same as the default state.
	 */
	@Test
	fun rowUp() = capture(
		name = "lumina_row_up",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionUp)
		},
	) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Right from the rail goes back to the tile focus came from, here the first tile of the second row.
	 */
	@Test
	fun railBackToRow() = capture(
		name = "lumina_rail_back_to_row",
		prepare = {
			press(Key.DirectionDown, times = 2)
			press(Key.DirectionLeft)
			press(Key.DirectionRight)
		},
	) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Up from the hero focuses the selected tab.
	 */
	@Test
	fun menuFocused() = capture("lumina_menu_focused", prepare = { press(Key.DirectionUp) }) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * The Movies tab, with the hero and rows of that library.
	 */
	@Test
	fun libraryTab() = capture(
		name = "lumina_library_tab",
		prepare = {
			press(Key.DirectionUp)
			press(Key.DirectionRight)
		},
	) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Right from the last hero button shows the next slide, a continuing series.
	 */
	@Test
	fun heroNext() = capture(
		name = "lumina_hero_next",
		prepare = { press(Key.DirectionRight, times = 2) },
	) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun failedState() = capture("lumina_failed") {
		LuminaHome(SampleLookData.failedState, NoLookActions)
	}
}
