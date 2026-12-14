package org.jellyfin.androidtv.ui.base

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The colours of the legacy Classic look, and of every screen that isn't in a look's theme. The colours that were
 * added for the looks ([ColorScheme.surface] and on) have the values of the matching XML theme attributes of
 * Theme.Jellyfin (see attrs.xml). For a look's colours see [lookColorScheme].
 */
fun colorScheme(): ColorScheme = ColorScheme(
	background = Color(0xFF101010),
	onBackground = Color(0xFFFFFFFF),
	button = Color(0xB3000000), // Extremely dark, near pure black
	onButton = Color(0xFFDDDDDD),
	buttonFocused = Color(0xE6CCCCCC),
	onButtonFocused = Color(0xFF444444),
	buttonDisabled = Color(0x33747474),
	onButtonDisabled = Color(0xFF686868),
)

/**
 * The colours of the Compose screens, from [LocalColorScheme] ([JellyfinTheme.colorScheme]).
 *
 * @property background the page
 * @property onBackground main text and icons on the page
 * @property onBackgroundSecondary supporting text on the page: details, descriptions, hints
 * @property surface a panel on the page: a row, a list, a side panel
 * @property surfaceElevated a panel over other panels: a dialog, a popup, a focused row
 * @property onSurface text and icons on [surface] and [surfaceElevated]
 * @property accent the look's colour for small highlights: selected values, checks, progress
 * @property onAccent text and icons on [accent]
 * @property focus the outline or fill of a focused element that isn't a button
 * @property onFocus text and icons on [focus]
 * @property divider lines between items
 * @property scrim dims what is behind a dialog or an overlay
 */
@Immutable
data class ColorScheme(
	val background: Color,
	val onBackground: Color,

	val button: Color,
	val onButton: Color,
	val buttonFocused: Color,
	val onButtonFocused: Color,
	val buttonDisabled: Color,
	val onButtonDisabled: Color,

	val onBackgroundSecondary: Color = Color(0xFFCCCCCC),
	val surface: Color = Color(0xFF1A1A1A),
	val surfaceElevated: Color = Color(0xFF202124),
	val onSurface: Color = Color(0xFFFFFFFF),
	val accent: Color = Color(0xFFBB86FC),
	val onAccent: Color = Color(0xFF000000),
	val focus: Color = Color(0xFFFFFFFF),
	val onFocus: Color = Color(0xFF000000),
	val divider: Color = Color(0x33FFFFFF),
	val scrim: Color = Color(0xB3000000),
)

val LocalColorScheme = staticCompositionLocalOf { colorScheme() }
