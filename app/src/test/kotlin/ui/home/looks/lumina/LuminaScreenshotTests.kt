package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.unit.IntSize
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.ui.home.looks.shared.LocalLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.LookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookImageSource
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.sdk.model.api.ImageType
import org.junit.Test

class LuminaScreenshotTests : LookScreenshotTest() {
	private companion object {
		/**
		 * How long another screen, like the details of a tile, takes the place of the home.
		 */
		private const val AWAY_MILLIS = 1_000L

		/**
		 * "Continue watching" with each kind of wide picture: an episode still, a movie with only a backdrop and no
		 * title logo, an episode still of a series without a logo, and a movie with a Thumb image.
		 */
		private val tileTitlesState = SampleLookData.state.copy(
			continueWatching = listOf(
				SampleLookData.continueWatching[0],
				SampleLookData.movies[6].copy(progress = 0.6f),
				SampleLookData.nextUp[1].copy(progress = 0.3f),
				SampleLookData.movies[0].copy(progress = 0.25f),
			),
		)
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
	 * Down from the hero, past its dots, focuses the first row, which moves up to the top.
	 */
	@Test
	fun rowFocused() = capture("lumina_row_focused", prepare = { press(Key.DirectionDown, times = 2) }) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Tiles whose pictures don't show the title get it from the look, over a dark fade: the series logo and "S3:E5"
	 * on an episode still, the title of a movie with only a backdrop and no logo, and the name of a series without a
	 * logo and "S4:E1" on an episode still. The movie with a Thumb image shows its own title and stays as it is.
	 */
	@Test
	fun tileTitles() = capture("lumina_tile_titles", prepare = { press(Key.DirectionDown, times = 2) }) {
		LuminaHome(tileTitlesState, NoLookActions)
	}

	/**
	 * Further along the first row, which scrolls to show the focused tile.
	 */
	@Test
	fun focusMoved() = capture(
		name = "lumina_focus_moved",
		prepare = {
			press(Key.DirectionDown, times = 2)
			press(Key.DirectionRight, times = 3)
		},
	) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	/**
	 * Down from the fourth tile of the first row: the second row, seen for the first time, starts at its first tile
	 * instead of the nearest one.
	 */
	@Test
	fun rowDown() {
		capture(
			name = "lumina_row_down",
			prepare = {
				press(Key.DirectionDown, times = 2)
				press(Key.DirectionRight, times = 3)
				press(Key.DirectionDown)
			},
		) {
			LuminaHome(SampleLookData.state, NoLookActions)
		}

		assertFocusedTile("Sundown Protocol")
	}

	/**
	 * Then Up goes back to the fourth tile of the first row, where focus left it: the same as `lumina_focus_moved`.
	 */
	@Test
	fun rowReturn() {
		capture(
			name = "lumina_row_return",
			prepare = {
				press(Key.DirectionDown, times = 2)
				press(Key.DirectionRight, times = 3)
				press(Key.DirectionDown)
				press(Key.DirectionUp)
			},
		) {
			LuminaHome(SampleLookData.state, NoLookActions)
		}

		assertFocusedTile("Velvet Static")
	}

	/**
	 * Up from the first row goes back to PLAY, with the page back at the top: the same as the default state.
	 */
	@Test
	fun rowUp() = capture(
		name = "lumina_row_up",
		prepare = {
			press(Key.DirectionDown, times = 2)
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
			press(Key.DirectionDown, times = 3)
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
				press(Key.DirectionDown, times = 3)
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
	 * The hero over a bright, nearly white backdrop: the tab names stay readable on their dark pill.
	 */
	@Test
	fun tabsOverBrightBackdrop() = capture("lumina_tabs_bright") {
		CompositionLocalProvider(LocalLookImageSource provides BrightBackdrops) {
			LuminaHome(SampleLookData.state, NoLookActions)
		}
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

	/**
	 * Down from PLAY focuses the dots of the hero. Right there shows the next slide, the same as `lumina_hero_next`,
	 * and focus stays on the dots instead of going back to PLAY.
	 */
	@Test
	fun heroDots() {
		capture(
			name = "lumina_hero_dots",
			prepare = {
				press(Key.DirectionDown)
				press(Key.DirectionRight)
			},
		) {
			LuminaHome(SampleLookData.state, NoLookActions)
		}

		compose.onNode(isFocused()).assert(hasContentDescription("Slide 2 of", substring = true))
	}

	@Test
	fun failedState() = capture("lumina_failed") {
		LuminaHome(SampleLookData.failedState, NoLookActions)
	}

	/**
	 * Checks that focus is on the tile of [title]. The sample pictures and the look write the title on the tile.
	 */
	private fun assertFocusedTile(title: String) {
		compose.onNode(isFocused()).assert(hasText(title, substring = true, ignoreCase = true))
	}
}

/**
 * Draws every backdrop bright, nearly white at the top like a summer sky, and the other images like
 * [SampleLookImageSource].
 */
private object BrightBackdrops : LookImageSource {
	private val sky = Brush.verticalGradient(
		0f to Color(0xFFFFFFFF),
		0.6f to Color(0xFFEAF2F8),
		1f to Color(0xFFD9C9A3),
	)

	@Composable
	override fun Image(
		image: JellyfinImage,
		size: IntSize,
		contentDescription: String?,
		contentScale: ContentScale,
		alignment: Alignment,
		modifier: Modifier,
		onError: () -> Unit,
	) {
		if (image.type == ImageType.BACKDROP) {
			Box(modifier = modifier.background(sky))
		} else {
			SampleLookImageSource.Image(image, size, contentDescription, contentScale, alignment, modifier, onError)
		}
	}
}
