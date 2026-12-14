package org.jellyfin.androidtv.ui.base

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.ember.EmberColors
import org.jellyfin.androidtv.ui.home.looks.lumina.LuminaColors
import org.jellyfin.androidtv.ui.home.looks.nocturne.NocturneColors
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.koin.core.context.GlobalContext

/**
 * The look the content is in, see [JellyfinTheme.look].
 */
val LocalLook = staticCompositionLocalOf { HomeStyle.CLASSIC }

/**
 * The colours of [look]: the colours of its home screen for the other Compose screens. The legacy Classic look
 * keeps [colorScheme].
 */
fun lookColorScheme(look: HomeStyle): ColorScheme = when (look) {
	HomeStyle.CLASSIC -> colorScheme()

	// Black, white focus, red for small highlights
	HomeStyle.EMBER -> ColorScheme(
		background = EmberColors.Background,
		onBackground = EmberColors.TextPrimary,
		button = EmberColors.MenuPill,
		onButton = EmberColors.TextPrimary,
		buttonFocused = EmberColors.TextPrimary,
		onButtonFocused = EmberColors.Background,
		buttonDisabled = Color(0x1FFFFFFF),
		onButtonDisabled = EmberColors.NumeralOutline,
		onBackgroundSecondary = EmberColors.TextSecondary,
		surface = Color(0xFF141414),
		surfaceElevated = EmberColors.Placeholder,
		onSurface = EmberColors.TextPrimary,
		accent = EmberColors.Accent,
		onAccent = EmberColors.TextPrimary,
		focus = EmberColors.TextPrimary,
		onFocus = EmberColors.Background,
		divider = EmberColors.MenuPill,
		scrim = Color(0xB3000000),
	)

	// Deep blue, see-through white buttons, white focus, blue for small highlights
	HomeStyle.LUMINA -> ColorScheme(
		background = LuminaColors.Background,
		onBackground = LuminaColors.TextPrimary,
		button = LuminaColors.Button,
		onButton = LuminaColors.TextPrimary,
		buttonFocused = LuminaColors.TextPrimary,
		onButtonFocused = LuminaColors.Background,
		buttonDisabled = Color(0x14FFFFFF),
		onButtonDisabled = LuminaColors.InactiveDot,
		onBackgroundSecondary = LuminaColors.TextSecondary,
		surface = LuminaColors.Surface,
		surfaceElevated = Color(0xFF26386B),
		onSurface = LuminaColors.TextPrimary,
		accent = Color(0xFF2E7CF6),
		onAccent = LuminaColors.TextPrimary,
		focus = LuminaColors.TextPrimary,
		onFocus = LuminaColors.Background,
		divider = Color(0x33FFFFFF),
		scrim = Color(0xB3050814),
	)

	// Near black, white focus, purple used sparingly
	HomeStyle.NOCTURNE -> ColorScheme(
		background = NocturneColors.Background,
		onBackground = NocturneColors.TextPrimary,
		button = NocturneColors.Button,
		onButton = NocturneColors.TextPrimary,
		buttonFocused = Color.White,
		onButtonFocused = NocturneColors.Background,
		buttonDisabled = Color(0x14FFFFFF),
		onButtonDisabled = NocturneColors.Inactive,
		onBackgroundSecondary = NocturneColors.TextSecondary,
		surface = NocturneColors.Surface,
		surfaceElevated = NocturneColors.Button,
		onSurface = NocturneColors.TextPrimary,
		accent = NocturneColors.Accent,
		onAccent = Color.White,
		focus = Color.White,
		onFocus = NocturneColors.Background,
		divider = NocturneColors.Inactive,
		scrim = Color(0xB3050507),
	)
}

/**
 * The font of [look]'s text, or null for the system font of the legacy Classic look. The fonts are downloaded in
 * the background (see [LookFonts]), text uses the system font until they are ready.
 */
fun lookFontFamily(look: HomeStyle): FontFamily? = when (look) {
	HomeStyle.CLASSIC -> null
	HomeStyle.EMBER, HomeStyle.NOCTURNE -> LookFonts.Inter
	HomeStyle.LUMINA -> LookFonts.NunitoSans
}

/**
 * The text of [look]: [Typography.default] in the look's font. The legacy Classic look keeps [Typography].
 */
fun lookTypography(look: HomeStyle): Typography = when (val font = lookFontFamily(look)) {
	null -> Typography()
	else -> Typography(default = TypographyDefaults.Default.merge(TextStyle(fontFamily = font)))
}

/**
 * The look chosen in the settings ([UserPreferences.homeStyle]), or the legacy Classic look where the preferences
 * can't be read (previews, screenshot tests).
 */
@Composable
fun rememberActiveLook(): HomeStyle = remember {
	GlobalContext.getOrNull()?.getOrNull<UserPreferences>()?.get(UserPreferences.homeStyle) ?: HomeStyle.CLASSIC
}

/**
 * The root of a Compose screen: [JellyfinTheme] with the colours ([lookColorScheme]) and font ([lookTypography]) of
 * [look], the chosen look by default. In the legacy Classic look it is the same as [JellyfinTheme] with its
 * defaults.
 */
@Composable
fun JellyfinLookTheme(
	look: HomeStyle = rememberActiveLook(),
	content: @Composable () -> Unit,
) = JellyfinTheme(
	colorScheme = lookColorScheme(look),
	typography = lookTypography(look),
	look = look,
	content = content,
)
