package org.jellyfin.androidtv.ui.base

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import org.jellyfin.androidtv.preference.constant.HomeStyle

/**
 * The colours, shapes and text of the Compose screens. Screens of the app start from [JellyfinLookTheme], which
 * picks them for the chosen look; this one changes a part of them for what is inside, like the toolbar buttons.
 *
 * @param look the look the content is in, for the parts a colour can't express (see [JellyfinTheme.look])
 */
@Composable
fun JellyfinTheme(
	colorScheme: ColorScheme = JellyfinTheme.colorScheme,
	shapes: Shapes = JellyfinTheme.shapes,
	typography: Typography = JellyfinTheme.typography,
	look: HomeStyle = JellyfinTheme.look,
	content: @Composable () -> Unit
) {
	CompositionLocalProvider(
		LocalLook provides look,
		LocalColorScheme provides colorScheme,
		LocalShapes provides shapes,
		LocalTypography provides typography
	) {
		ProvideTextStyle(value = typography.default, content = content)
	}
}

object JellyfinTheme {
	val colorScheme: ColorScheme
		@Composable @ReadOnlyComposable get() = LocalColorScheme.current

	val typography: Typography
		@Composable @ReadOnlyComposable get() = LocalTypography.current

	val shapes: Shapes
		@Composable @ReadOnlyComposable get() = LocalShapes.current

	/**
	 * The look the content is in: [HomeStyle.CLASSIC] outside of a look.
	 */
	val look: HomeStyle
		@Composable @ReadOnlyComposable get() = LocalLook.current
}
