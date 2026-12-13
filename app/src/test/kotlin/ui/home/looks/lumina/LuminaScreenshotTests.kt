package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.input.key.Key
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class LuminaScreenshotTests : LookScreenshotTest() {
	private companion object {
		/**
		 * How long another screen, like the details of a tile, takes the place of the home.
		 */
		private const val AWAY_MILLIS = 1_000L
	}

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
	 * Back from another screen, like the details of a tile: the home left the screen and kept only its saved
	 * state, and focus is on the same tile again, the third of the second row.
	 */
	@Test
	fun backFromDetails() {
		var shown by mutableStateOf(true)
		var left = 0
		capture(
			name = "lumina_back_from_details",
			prepare = {
				press(Key.DirectionDown, times = 2)
				press(Key.DirectionRight, times = 2)
				shown = false
				Snapshot.sendApplyNotifications()
				waitFor(AWAY_MILLIS)
				shown = true
				Snapshot.sendApplyNotifications()
			},
		) {
			val savedStates = rememberSaveableStateHolder()
			if (shown) {
				savedStates.SaveableStateProvider("home") {
					DisposableEffect(Unit) { onDispose { left++ } }
					LuminaHome(SampleLookData.state, NoLookActions)
				}
			}
		}

		// The home really left the composition in between, so its focus came back from the saved state
		left shouldBe 1
	}

	/**
	 * Up from the hero focuses the selected tab.
	 */
	@Test
	fun menuFocused() = capture("lumina_menu_focused", prepare = { press(Key.DirectionUp) }) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Left from the first tab opens the rail, like Left from PLAY.
	 */
	@Test
	fun tabsLeft() = capture(
		name = "lumina_tabs_left",
		prepare = {
			press(Key.DirectionUp)
			press(Key.DirectionLeft)
		},
	) {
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
