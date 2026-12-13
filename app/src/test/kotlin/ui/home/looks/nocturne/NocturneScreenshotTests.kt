package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class NocturneScreenshotTests : LookScreenshotTest() {
	private companion object {
		/**
		 * Time after Back, like after a key press.
		 */
		private const val BACK_MILLIS = 600L

		// The buttons and menu items that should have focus
		private const val PLAY = "Play"
		private const val GO_TO_SERIES = "Go to series"
		private const val HOME = "Home"
		private const val RETRY = "Try again"
	}

	private fun assertFocused(text: String) {
		compose.onNodeWithText(text).assertIsFocused()
	}

	/**
	 * Presses Back like the remote does: the key goes to the activity, which hands it to its back callbacks.
	 */
	private fun pressBack() {
		val activity = (compose as AndroidComposeTestRule<*, *>).activity
		compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
		waitFor(BACK_MILLIS)
	}

	@Composable
	private fun home(state: HomeLooksState = SampleLookData.state) = NocturneHome(state, NoLookActions)

	@Test
	fun defaultState() = capture("nocturne_default", prepare = { assertFocused(PLAY) }) {
		home()
	}

	@Test
	fun menuOpen() = capture(
		name = "nocturne_menu_open",
		prepare = {
			press(Key.DirectionLeft)
			assertFocused(HOME)
		},
	) {
		home()
	}

	@Test
	fun firstRow() = capture("nocturne_first_row", prepare = { press(Key.DirectionDown) }) {
		home()
	}

	@Test
	fun rowMoved() = capture(
		name = "nocturne_row_moved",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionRight, times = 3)
		},
	) {
		home()
	}

	@Test
	fun lowerRow() = capture("nocturne_lower_row", prepare = { press(Key.DirectionDown, times = 3) }) {
		home()
	}

	@Test
	fun nextSlide() = capture(
		name = "nocturne_next_slide",
		prepare = {
			press(Key.DirectionRight)
			assertFocused(GO_TO_SERIES)
		},
	) {
		home()
	}

	@Test
	fun upFromFirstRow() = capture(
		name = "nocturne_up_from_first_row",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionUp)
			assertFocused(PLAY)
		},
	) {
		home()
	}

	@Test
	fun leftFromRow() = capture(
		name = "nocturne_left_from_row",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionRight, times = 2)
			press(Key.DirectionLeft, times = 3)
			assertFocused(HOME)
		},
	) {
		home()
	}

	@Test
	fun rightFromMenu() = capture(
		name = "nocturne_right_from_menu",
		prepare = {
			press(Key.DirectionRight)
			press(Key.DirectionUp)
			assertFocused(HOME)
			press(Key.DirectionRight)
			assertFocused(GO_TO_SERIES)
		},
	) {
		home()
	}

	@Test
	fun backToTop() = capture(
		name = "nocturne_back_to_top",
		prepare = {
			press(Key.DirectionDown, times = 3)
			pressBack()
			assertFocused(PLAY)
		},
	) {
		home()
	}

	@Test
	fun backToMenu() = capture(
		name = "nocturne_back_to_menu",
		prepare = {
			press(Key.DirectionDown)
			pressBack()
			pressBack()
			assertFocused(HOME)
		},
	) {
		home()
	}

	@Test
	fun titlesWithoutLogo() = capture("nocturne_no_logo") {
		home(SampleLookData.state.copy(featured = listOf(SampleLookData.shows[7], SampleLookData.movies[10])))
	}

	@Test
	fun withoutHero() = capture("nocturne_no_hero") {
		home(SampleLookData.state.copy(featured = emptyList()))
	}

	@Test
	fun upWithoutHero() = capture(
		name = "nocturne_no_hero_up",
		prepare = {
			press(Key.DirectionUp)
			assertFocused(HOME)
		},
	) {
		home(SampleLookData.state.copy(featured = emptyList()))
	}

	@Test
	fun loadingState() = capture("nocturne_loading") {
		home(SampleLookData.loadingState)
	}

	@Test
	fun failedState() = capture("nocturne_failed", prepare = { assertFocused(RETRY) }) {
		home(SampleLookData.failedState)
	}
}
