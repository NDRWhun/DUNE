package org.jellyfin.androidtv.ui.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDateTime

class NextUpDateCutoffTests : FunSpec({
	val now = LocalDateTime.of(2026, 12, 12, 20, 30)

	test("getNextUpDateCutoff() is null while the setting is off") {
		getNextUpDateCutoff(0, now) shouldBe null
		getNextUpDateCutoff(-1, now) shouldBe null
	}

	test("getNextUpDateCutoff() goes back the chosen number of days") {
		getNextUpDateCutoff(7, now) shouldBe LocalDateTime.of(2026, 12, 5, 20, 30)
		getNextUpDateCutoff(30, now) shouldBe LocalDateTime.of(2026, 11, 12, 20, 30)
		getNextUpDateCutoff(365, now) shouldBe LocalDateTime.of(2025, 12, 12, 20, 30)
	}
})
