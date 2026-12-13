package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.ui.input.key.Key
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class NocturneScreenshotTests : LookScreenshotTest() {
	@Test
	fun defaultState() = capture("nocturne_default") {
		NocturneHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun focusMoved() = capture(
		name = "nocturne_focus_moved",
		prepare = {
			press(Key.DirectionDown)
			press(Key.DirectionRight, times = 3)
		},
	) {
		NocturneHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun menuFocused() = capture("nocturne_menu_focused", prepare = { press(Key.DirectionUp) }) {
		NocturneHome(SampleLookData.state, NoLookActions)
	}

	@Test
	fun failedState() = capture("nocturne_failed") {
		NocturneHome(SampleLookData.failedState, NoLookActions)
	}
}
