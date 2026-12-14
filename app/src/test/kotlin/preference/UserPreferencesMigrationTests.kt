package org.jellyfin.androidtv.preference

import android.content.Context
import androidx.preference.PreferenceManager
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.preference.constant.AppTheme
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.servertest.createTestContext

/**
 * Preferences as an older version of the app left them: [values], at store version [version].
 */
private fun contextWithStore(version: Int, values: Map<String, String> = emptyMap()): Context {
	val context = createTestContext()
	PreferenceManager.getDefaultSharedPreferences(context).edit().apply {
		putInt("store_version", version)
		values.forEach { (key, value) -> putString(key, value) }
	}.commit()
	return context
}

class UserPreferencesMigrationTests : FunSpec({
	test("New installs start with the Lumina look and its theme") {
		val preferences = UserPreferences(createTestContext())

		preferences[UserPreferences.homeStyle] shouldBe HomeStyle.LUMINA
		preferences[UserPreferences.appTheme] shouldBe AppTheme.LUMINA
	}

	test("An update keeps Classic and the old default theme when they were never changed") {
		val preferences = UserPreferences(contextWithStore(version = 8))

		preferences[UserPreferences.homeStyle] shouldBe HomeStyle.CLASSIC
		preferences[UserPreferences.appTheme] shouldBe AppTheme.LEGACY_DEFAULT
	}

	test("An update keeps a look and a theme that were chosen") {
		val preferences = UserPreferences(
			contextWithStore(
				version = 8,
				values = mapOf(
					UserPreferences.homeStyle.key to HomeStyle.NOCTURNE.name,
					UserPreferences.appTheme.key to AppTheme.EMERALD.name,
				),
			),
		)

		preferences[UserPreferences.homeStyle] shouldBe HomeStyle.NOCTURNE
		preferences[UserPreferences.appTheme] shouldBe AppTheme.EMERALD
	}
})
