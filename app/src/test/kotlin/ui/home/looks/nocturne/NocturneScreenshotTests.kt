package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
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

		/**
		 * How long another screen, like the details of a tile, takes the place of the home.
		 */
		private const val AWAY_MILLIS = 1_000L

		/**
		 * Time for a change of the content, like a reload, to show.
		 */
		private const val CHANGE_MILLIS = 600L

		/**
		 * Longer than a hero slide shows before the next one, and shorter than two.
		 */
		private const val SLIDE_WAIT_MILLIS = 10_000L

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
	 * Titles show more than once (on the tile, under it, and in other rows), so a tile is found by its focus and a
	 * text on it: the title in its picture, logo or text (in capitals), or the season and episode of an episode,
	 * like "S1:E3".
	 */
	private fun assertTileFocused(text: String) {
		compose.onNode(isFocused() and hasText(text, ignoreCase = true)).assertExists()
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
	private fun Home(state: HomeLooksState = SampleLookData.state) = NocturneHome(state, NoLookActions)

	@Test
	fun defaultState() = capture("nocturne_default", prepare = { assertFocused(PLAY) }) {
		Home()
	}

	@Test
	fun menuOpen() = capture(
		name = "nocturne_menu_open",
		prepare = {
			press(Key.DirectionLeft)
			assertFocused(HOME)
		},
	) {
		Home()
	}

	@Test
	fun firstRow() = capture("nocturne_first_row", prepare = { press(Key.DirectionDown) }) {
		Home()
	}

	@Test
	fun rowMoved() = capture(
		name = "nocturne_row_moved",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionRight, times = 3)
		},
	) {
		Home()
	}

	/**
	 * Next up: episode stills, which don't show the title, named on the tile by the logo or the title of their
	 * series and their season and episode. The line under the tile with focus names the episode.
	 */
	@Test
	fun lowerRow() = capture(
		name = "nocturne_lower_row",
		prepare = {
			press(Key.DirectionDown, times = 3)
			assertTileFocused("S2:E4")
		},
	) {
		Home()
	}

	/**
	 * A backdrop tile of a movie without a logo shows the title in text, which makes way for the line under the tile
	 * while it has focus, so the name doesn't show twice.
	 */
	@Test
	fun tileWithoutLogo() = capture(
		name = "nocturne_tile_without_logo",
		prepare = {
			press(Key.DirectionDown, times = 4)
			press(Key.DirectionRight, times = 6)
			assertTileFocused("Copper Valley")
		},
	) {
		Home()
	}

	/**
	 * Up and Down go to the tile a row had last, not to the nearest one. From the last tile of the first row, Down
	 * goes to the first tile of the next row, and Up from its second tile goes back to the last tile.
	 */
	@Test
	fun rowsRememberTheirTile() = capture(
		name = "nocturne_rows_remember",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionRight, times = 7)
			press(Key.DirectionDown)
			assertTileFocused("S3:E5")
			press(Key.DirectionRight)
			press(Key.DirectionUp)
			assertTileFocused("Velvet Static")
		},
	) {
		Home()
	}

	@Test
	fun nextSlide() = capture(
		name = "nocturne_next_slide",
		prepare = {
			press(Key.DirectionRight)
			assertFocused(GO_TO_SERIES)
		},
	) {
		Home()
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
		Home()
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
		Home()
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
		Home()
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
		Home()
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
		Home()
	}

	/**
	 * Back from another screen, like the details of a tile: the home left the screen and kept only its saved
	 * state, and focus is on the same tile again, the third of the second row (the episode "Whiteout", S1:E3).
	 */
	@Test
	fun backFromDetails() {
		var shown by mutableStateOf(true)
		capture(
			name = "nocturne_back_from_details",
			prepare = {
				press(Key.DirectionDown, times = 2)
				press(Key.DirectionRight, times = 2)
				shown = false
				Snapshot.sendApplyNotifications()
				waitFor(AWAY_MILLIS)
				shown = true
				Snapshot.sendApplyNotifications()
				waitFor(AWAY_MILLIS)
				assertTileFocused("S1:E3")
			},
		) {
			val savedStates = rememberSaveableStateHolder()
			if (shown) {
				savedStates.SaveableStateProvider("home") { Home() }
			}
		}
	}

	/**
	 * A reload takes away the focused tile, as after watching it to the end: the tile in its place gets focus.
	 */
	@Test
	fun tileGone() {
		var state by mutableStateOf(SampleLookData.state)
		capture(
			name = "nocturne_tile_gone",
			prepare = {
				press(Key.DirectionDown, times = 2)
				press(Key.DirectionRight, times = 2)
				val watched = state.continueWatching[2]
				state = state.copy(continueWatching = state.continueWatching - watched)
				Snapshot.sendApplyNotifications()
				waitFor(CHANGE_MILLIS)
				assertTileFocused("Velvet Static")
			},
		) {
			Home(state)
		}
	}

	/**
	 * A reload takes away the focused row: the row in its place gets focus, on its first tile (the episode
	 * "Dead Drop", S2:E4).
	 */
	@Test
	fun rowGone() {
		var state by mutableStateOf(SampleLookData.state)
		capture(
			name = "nocturne_row_gone",
			prepare = {
				press(Key.DirectionDown, times = 2)
				state = state.copy(continueWatching = emptyList())
				Snapshot.sendApplyNotifications()
				waitFor(CHANGE_MILLIS)
				assertTileFocused("S2:E4")
			},
		) {
			Home(state)
		}
	}

	/**
	 * The hero doesn't move on while a row has focus and the hero is out of view: back on it, it shows the same
	 * slide.
	 */
	@Test
	fun heroWaits() = capture(
		name = "nocturne_hero_waits",
		prepare = {
			press(Key.DirectionDown)
			waitFor(SLIDE_WAIT_MILLIS)
			press(Key.DirectionUp)
			assertFocused(PLAY)
		},
	) {
		Home()
	}

	@Test
	fun titlesWithoutLogo() = capture("nocturne_no_logo") {
		Home(SampleLookData.state.copy(featured = listOf(SampleLookData.shows[7], SampleLookData.movies[10])))
	}

	@Test
	fun withoutHero() = capture("nocturne_no_hero") {
		Home(SampleLookData.state.copy(featured = emptyList()))
	}

	@Test
	fun upWithoutHero() = capture(
		name = "nocturne_no_hero_up",
		prepare = {
			press(Key.DirectionUp)
			assertFocused(HOME)
		},
	) {
		Home(SampleLookData.state.copy(featured = emptyList()))
	}

	/**
	 * Everything reloads on a server without hero titles: the page stays while it loads, with focus on the same
	 * tile, instead of leaving the screen empty.
	 */
	@Test
	fun reloadWithoutHero() {
		var state by mutableStateOf(SampleLookData.state.copy(featured = emptyList()))
		capture(
			name = "nocturne_no_hero_reload",
			prepare = {
				press(Key.DirectionDown)
				press(Key.DirectionRight)
				state = state.copy(loading = true)
				Snapshot.sendApplyNotifications()
				waitFor(CHANGE_MILLIS)
				assertTileFocused("Quiet Engines")
			},
		) {
			Home(state)
		}
	}

	@Test
	fun loadingState() = capture("nocturne_loading") {
		Home(SampleLookData.loadingState)
	}

	@Test
	fun failedState() = capture("nocturne_failed", prepare = { assertFocused(RETRY) }) {
		Home(SampleLookData.failedState)
	}
}
