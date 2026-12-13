package org.jellyfin.androidtv.preference.constant

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class HomeStyleTests : FunSpec({
	test("The Ember, Lumina and Nocturne themes come with their home style") {
		AppTheme.EMBER.homeStyle shouldBe HomeStyle.EMBER
		AppTheme.LUMINA.homeStyle shouldBe HomeStyle.LUMINA
		AppTheme.NOCTURNE.homeStyle shouldBe HomeStyle.NOCTURNE
	}

	test("Other themes leave the home style alone") {
		AppTheme.entries
			.filterNot { it == AppTheme.EMBER || it == AppTheme.LUMINA || it == AppTheme.NOCTURNE }
			.forEach { it.homeStyle.shouldBeNull() }
	}
})
