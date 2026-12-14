package org.jellyfin.androidtv.preference.constant

import org.jellyfin.androidtv.R
import org.jellyfin.preference.PreferenceEnum

/**
 * The look of the home screen. [CLASSIC] is the original home screen, the other styles are the
 * Compose home screens in `ui/home/looks`.
 */
enum class HomeStyle(
	override val nameRes: Int,
) : PreferenceEnum {
	/**
	 * The original home screen. A legacy look: it keeps working and looks as it always did, but gets no new theme
	 * work. New installs start with [LUMINA].
	 */
	CLASSIC(R.string.pref_home_style_classic),

	/**
	 * Black, with a top menu and rows of posters where the focused poster opens up into a wide image.
	 */
	EMBER(R.string.pref_theme_ember),

	/**
	 * Deep blue, with a full-screen hero, tabs at the top and an icon rail on the left.
	 */
	LUMINA(R.string.pref_theme_lumina),

	/**
	 * Near black and purple, with a full-screen hero and a slim rail that opens into a menu.
	 */
	NOCTURNE(R.string.pref_theme_nocturne),
}

/**
 * The home style that comes with a theme, or null when the theme has no home style of its own.
 */
val AppTheme.homeStyle: HomeStyle?
	get() = when (this) {
		AppTheme.EMBER -> HomeStyle.EMBER
		AppTheme.LUMINA -> HomeStyle.LUMINA
		AppTheme.NOCTURNE -> HomeStyle.NOCTURNE
		else -> null
	}
