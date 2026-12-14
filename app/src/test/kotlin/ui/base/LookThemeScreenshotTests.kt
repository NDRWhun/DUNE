package org.jellyfin.androidtv.ui.base

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.base.button.IconButton
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.junit.Test

/**
 * The Compose colours and font of each look ([JellyfinLookTheme]): the page, a panel like a menu with its text,
 * a divider and an accent, and the base buttons with the first one focused.
 */
class LookThemeScreenshotTests : LookScreenshotTest() {
	@Composable
	private fun Sample() {
		val colors = JellyfinTheme.colorScheme
		val focus = remember { FocusRequester() }

		Column(
			verticalArrangement = Arrangement.spacedBy(24.dp),
			modifier = Modifier
				.fillMaxSize()
				.background(colors.background)
				.padding(48.dp),
		) {
			Text("Choose a server", color = colors.onBackground, style = LocalTextStyle.current.copy(fontSize = 32.sp))
			Text("Servers found on this network", color = colors.onBackgroundSecondary)

			Column(
				verticalArrangement = Arrangement.spacedBy(12.dp),
				modifier = Modifier
					.width(360.dp)
					.background(colors.surfaceElevated, RoundedCornerShape(8.dp))
					.padding(16.dp),
			) {
				Text("Play from beginning", color = colors.onSurface)
				Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
				Text("Mark as watched", color = colors.onSurface)
				Box(Modifier.width(120.dp).height(4.dp).background(colors.accent))
			}

			Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
				// Clickables only take focus outside of touch mode, and the tests run in touch mode
				val source = remember { MutableInteractionSource() }
				Button(
					onClick = {},
					modifier = Modifier.focusRequester(focus).focusable(interactionSource = source),
					interactionSource = source,
				) { Text("Got it") }
				Button(onClick = {}) { Text("Cancel") }
				Button(onClick = {}, enabled = false) { Text("Disabled") }
				IconButton(onClick = {}) {
					Icon(painterResource(R.drawable.ic_settings), contentDescription = null, modifier = Modifier.size(20.dp))
				}
			}
		}

		InitialFocus(focus)
	}

	private fun captureLook(look: HomeStyle) = capture("look_theme_${look.name.lowercase()}") {
		JellyfinLookTheme(look) { Sample() }
	}

	@Test
	fun classic() = captureLook(HomeStyle.CLASSIC)

	@Test
	fun ember() = captureLook(HomeStyle.EMBER)

	@Test
	fun lumina() = captureLook(HomeStyle.LUMINA)

	@Test
	fun nocturne() = captureLook(HomeStyle.NOCTURNE)
}
