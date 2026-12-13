package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.ui.input.key.Key
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class LuminaScreenshotTests : LookScreenshotTest() {
	@Test
	fun defaultState() = capture("lumina_default") {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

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

	@Test
	fun menuFocused() = capture("lumina_menu_focused", prepare = { press(Key.DirectionUp) }) {
		LuminaHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun failedState() = capture("lumina_failed") {
		LuminaHome(SampleLookData.failedState, NoLookActions)
	}
}
