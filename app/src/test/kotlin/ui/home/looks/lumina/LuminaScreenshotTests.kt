package org.jellyfin.androidtv.ui.home.looks.lumina

import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class LuminaScreenshotTests : LookScreenshotTest() {
	@Test
	fun defaultState() = capture("lumina_default") {
		LuminaHome(SampleLookData.state, NoLookActions)
	}
}
