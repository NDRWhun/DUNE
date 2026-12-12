package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.ui.input.key.Key
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class EmberScreenshotTests : LookScreenshotTest() {
	@Test
	fun defaultState() = capture("ember_default") {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun focusMoved() = capture(
		name = "ember_focus_moved",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionRight, times = 3)
		},
	) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun menuFocused() = capture("ember_menu_focused", prepare = { press(Key.DirectionUp) }) {
		EmberHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun failedState() = capture("ember_failed") {
		EmberHome(SampleLookData.failedState, NoLookActions)
	}
}
