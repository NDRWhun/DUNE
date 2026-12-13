package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.ui.input.key.Key
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class EmberScreenshotTests : LookScreenshotTest() {
	/**
	 * The first title of the first row is focused and expanded.
	 */
	@Test
	fun defaultState() = capture("ember_default") {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun thirdTile() = capture("ember_third_tile", prepare = { press(Key.DirectionRight, times = 2) }) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Continue watching, next up, then the Top 10 movies.
	 */
	@Test
	fun topTenRow() = capture("ember_top_ten", prepare = { press(Key.DirectionDown, times = 2) }) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun menuFocused() = capture("ember_menu_focused", prepare = { press(Key.DirectionUp) }) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Down from the menu goes back to the title that had focus.
	 */
	@Test
	fun backFromMenu() = capture(
		name = "ember_menu_down",
		prepare = {
			press(Key.DirectionRight)
			press(Key.DirectionUp)
			press(Key.DirectionDown)
		},
	) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Shows picked in the menu: its rows show and the menu keeps focus.
	 */
	@Test
	fun pagePicked() = capture(
		name = "ember_page_picked",
		prepare = {
			press(Key.DirectionUp)
			press(Key.DirectionRight)
			press(Key.DirectionCenter)
			// A page is picked when OK is released. In these tests a key's release is only handled together with
			// the next key, so one more key that goes nowhere: nothing is above the menu.
			press(Key.DirectionUp)
		},
	) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * The Shows page, opened from the menu, with focus back in its first row.
	 */
	@Test
	fun showsPage() = capture(
		name = "ember_shows_page",
		prepare = {
			press(Key.DirectionUp)
			press(Key.DirectionRight)
			press(Key.DirectionCenter)
			press(Key.DirectionDown)
		},
	) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * The last item of the menu, then down to its last row: the libraries.
	 */
	@Test
	fun myPage() = capture(
		name = "ember_my_page",
		prepare = {
			press(Key.DirectionUp)
			press(Key.DirectionRight, times = 4)
			press(Key.DirectionCenter)
			press(Key.DirectionDown, times = 4)
		},
	) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun loadingState() = capture("ember_loading") {
		EmberHome(SampleLookData.loadingState, NoLookActions)
	}

	@Test
	fun failedState() = capture("ember_failed") {
		EmberHome(SampleLookData.failedState, NoLookActions)
	}
}
