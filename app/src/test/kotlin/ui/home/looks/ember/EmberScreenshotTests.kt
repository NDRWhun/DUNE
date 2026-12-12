package org.jellyfin.androidtv.ui.home.looks.ember

import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.NoLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.junit.Test

class EmberScreenshotTests : LookScreenshotTest() {
	@Test
	fun defaultState() = capture("ember_default") {
		EmberHome(SampleLookData.state, NoLookActions)
	}
}
