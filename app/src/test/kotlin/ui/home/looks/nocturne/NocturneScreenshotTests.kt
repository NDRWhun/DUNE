package org.jellyfin.androidtv.ui.home.looks.nocturne

import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class NocturneScreenshotTests : LookScreenshotTest() {
	@Test
	fun defaultState() = capture("nocturne_default") {
		NocturneHome(SampleLookData.state, NoLookActions)
	}
}
