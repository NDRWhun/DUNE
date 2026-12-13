package org.jellyfin.androidtv.ui.home.looks.ember

import android.view.View
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookImages
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class EmberScreenshotTests : LookScreenshotTest() {
	private companion object {
		/**
		 * Time for Back or a reload to scroll and move focus.
		 */
		private const val STEP_MILLIS = 600L
	}

	/**
	 * Where the look listens for Back: the activity's dispatcher, which the remote's Back button goes through.
	 */
	private var backDispatcher: OnBackPressedDispatcher? = null

	private fun pressBack() {
		checkNotNull(backDispatcher) { "No Back dispatcher" }.onBackPressed()
		waitFor(STEP_MILLIS)
	}

	/**
	 * The look with [state], which a test can change to show what a reload does.
	 */
	@Composable
	private fun Ember(state: HomeLooksState = SampleLookData.state) {
		val view = LocalView.current
		SideEffect { backDispatcher = view.findViewTreeOnBackPressedDispatcherOwner()?.onBackPressedDispatcher }
		EmberHome(state, NoLookActions)
	}

	/**
	 * Like [capture], but after [prepare] the look goes away and comes back from its saved state, like the home
	 * screen when another screen opened over it (details, search) and then closed. The app clears focus before it
	 * opens the other screen, and the system can then put focus on the first menu item by itself.
	 */
	private fun captureComingBack(name: String, prepare: () -> Unit) {
		var shown by mutableStateOf(true)
		var view: View? = null
		var registry: SaveableStateRegistry? = null
		var saved: Map<String, List<Any?>>? = null

		capture(
			name = name,
			prepare = {
				prepare()
				compose.runOnUiThread { checkNotNull(view) { "No view" }.clearFocus() }
				waitFor(STEP_MILLIS)
				compose.runOnUiThread { saved = checkNotNull(registry) { "No saved state" }.performSave() }
				shown = false
				Snapshot.sendApplyNotifications()
				waitFor(STEP_MILLIS)
				shown = true
				Snapshot.sendApplyNotifications()
			},
		) {
			if (shown) {
				// Only what the app can save in a Bundle
				val parent = LocalSaveableStateRegistry.current
				val current = remember { SaveableStateRegistry(saved) { parent?.canBeSaved(it) ?: true } }
				val composeView = LocalView.current
				SideEffect {
					registry = current
					view = composeView
				}
				CompositionLocalProvider(LocalSaveableStateRegistry provides current) { Ember() }
			}
		}
	}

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
	 * The last item of the menu, then down to the top of its page: the avatar, the user's name and the buttons,
	 * with the favorites under them.
	 */
	@Test
	fun myProfile() = capture(
		name = "ember_my_profile",
		prepare = {
			press(Key.DirectionUp)
			press(Key.DirectionRight, times = 4)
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

	/**
	 * The first two titles have no pictures at all: the expanded one shows its title once, at the bottom left, and
	 * the next one its title in the middle of the poster's place.
	 */
	@Test
	fun noArtwork() {
		val bare = SampleLookData.continueWatching.mapIndexed { index, item ->
			if (index < 2) item.copy(images = LookImages()) else item
		}
		capture("ember_no_artwork") {
			EmberHome(SampleLookData.state.copy(continueWatching = bare), NoLookActions)
		}
	}

	/**
	 * Continue watching without backdrops. The series of the second episode has no poster either, so the server
	 * gives the episode's own picture, a still without the title, in its place.
	 */
	private val withoutBackdrops = SampleLookData.continueWatching.mapIndexed { index, item ->
		val images = item.images.copy(backdrop = null)
		item.copy(images = if (index == 2) images.copy(poster = images.primary) else images)
	}

	/**
	 * The expanded episode shows its still with the logo of its series. The second episode shows its title in the
	 * poster's place, like a title without a poster.
	 */
	@Test
	fun noBackdrops() = capture("ember_no_backdrops") {
		EmberHome(SampleLookData.state.copy(continueWatching = withoutBackdrops), NoLookActions)
	}

	/**
	 * The expanded movie shows its Thumb image, which has the title already: the tile adds no logo.
	 */
	@Test
	fun thumbTile() = capture("ember_thumb_tile", prepare = { press(Key.DirectionRight) }) {
		EmberHome(SampleLookData.state.copy(continueWatching = withoutBackdrops), NoLookActions)
	}

	@Test
	fun loadingState() = capture("ember_loading") {
		EmberHome(SampleLookData.loadingState, NoLookActions)
	}

	@Test
	fun failedState() = capture("ember_failed") {
		EmberHome(SampleLookData.failedState, NoLookActions)
	}

	/**
	 * Back from a lower row: the page scrolls to the top and its first title gets focus.
	 */
	@Test
	fun backToTop() = capture(
		name = "ember_back_to_top",
		prepare = {
			press(Key.DirectionDown, times = 2)
			press(Key.DirectionRight, times = 2)
			pressBack()
		},
	) {
		Ember()
	}

	/**
	 * A second Back goes to the menu.
	 */
	@Test
	fun backToMenu() = capture(
		name = "ember_back_to_menu",
		prepare = {
			press(Key.DirectionDown, times = 2)
			pressBack()
			pressBack()
		},
	) {
		Ember()
	}

	/**
	 * A reload takes away the focused title, as after watching it to the end: the title in its place gets focus.
	 */
	@Test
	fun titleGone() {
		var state by mutableStateOf(SampleLookData.state)
		capture(
			name = "ember_title_gone",
			prepare = {
				press(Key.DirectionRight, times = 2)
				val watched = state.continueWatching[2]
				state = state.copy(continueWatching = state.continueWatching - watched)
				Snapshot.sendApplyNotifications()
			},
		) {
			Ember(state)
		}
	}

	/**
	 * A reload takes away the focused row: the row in its place gets focus.
	 */
	@Test
	fun rowGone() {
		var state by mutableStateOf(SampleLookData.state)
		capture(
			name = "ember_row_gone",
			prepare = {
				press(Key.DirectionDown)
				state = state.copy(nextUp = emptyList())
				Snapshot.sendApplyNotifications()
			},
		) {
			Ember(state)
		}
	}

	/**
	 * The Top 10 movies load first and their first title gets focus. Continue watching and Next up load later and
	 * come before them: the page goes back to its top, and the first title of Continue watching gets focus.
	 */
	@Test
	fun rowsArriveAbove() {
		var state by mutableStateOf(
			SampleLookData.state.copy(loading = true, continueWatching = emptyList(), nextUp = emptyList()),
		)
		capture(
			name = "ember_rows_arrive_above",
			prepare = {
				state = SampleLookData.state
				Snapshot.sendApplyNotifications()
			},
		) {
			Ember(state)
		}
	}

	/**
	 * Back from the details of the third title of Next up: the title has focus again, in its row at the top.
	 */
	@Test
	fun backFromTitle() = captureComingBack("ember_back_from_title") {
		press(Key.DirectionDown)
		press(Key.DirectionRight, times = 2)
	}

	/**
	 * Back from search, opened with the search icon: the icon has focus again, the rows stay where they were.
	 */
	@Test
	fun backFromSearch() = captureComingBack("ember_back_from_search") {
		press(Key.DirectionUp)
		press(Key.DirectionLeft)
		press(Key.DirectionCenter)
		// Search opens when OK is released, which these tests only handle with the next key: nothing is above it
		press(Key.DirectionUp)
	}

	/**
	 * Try again on the error message: focus waits on the menu while the page loads, as there is nothing else to
	 * focus, and stays there when the rows show up.
	 */
	@Test
	fun retried() {
		var state by mutableStateOf(SampleLookData.failedState)
		capture(
			name = "ember_retried",
			prepare = {
				state = SampleLookData.loadingState
				Snapshot.sendApplyNotifications()
				waitFor(STEP_MILLIS)
				state = SampleLookData.state
				Snapshot.sendApplyNotifications()
			},
		) {
			Ember(state)
		}
	}
}
