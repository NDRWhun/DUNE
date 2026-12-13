package org.jellyfin.androidtv.ui.playback.overlay.look

import android.content.Context
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import coil3.ImageLoader
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.shared.CoilLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.LocalLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.compose.koinInject

/**
 * The view of the controls of a look, for the player screen. It goes over the video and under the skip prompt.
 */
fun createPlayerLookView(context: Context, controller: PlayerLookController): ComposeView = ComposeView(context).apply {
	setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
	setContent { PlayerLookLayer(controller) }
}

/**
 * How long the video stays paused, without the controls, before the Ember look shows what plays over it.
 */
private const val PAUSED_INFO_DELAY_MS = 5_000L

/**
 * Frames to wait for a panel or the controls to focus their own button, before the layer takes the focus back.
 */
private const val FOCUS_CHECK_FRAMES = 3

/**
 * The controls of a look. The layer keeps the focus while they are hidden and gives every key to the controller
 * first, which shows them, or handles the key like the original controls do without them.
 */
@Composable
internal fun PlayerLookLayer(controller: PlayerLookController) {
	val api = koinInject<ApiClient>()
	val imageLoader = koinInject<ImageLoader>()
	val context = LocalContext.current
	val imageSource = remember(api, imageLoader) { CoilLookImageSource(context.applicationContext, api, imageLoader) }

	val media by controller.media.collectAsState()
	val controls by controller.controls.collectAsState()
	val layerFocus = remember { FocusRequester() }
	var layerHasFocus by remember { mutableStateOf(false) }

	CompositionLocalProvider(LocalLookImageSource provides imageSource) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.onPreviewKeyEvent { event -> controller.onKeyEvent(event.nativeKeyEvent) }
				.onFocusChanged { layerHasFocus = it.hasFocus }
				.focusRequester(layerFocus)
				.focusable(),
		) {
			when (controller.style) {
				HomeStyle.EMBER -> EmberPlayerControls(controller, media, controls)
				HomeStyle.LUMINA -> LuminaPlayerControls(controller, media, controls)
				HomeStyle.NOCTURNE -> NocturnePlayerControls(controller, media, controls)
				HomeStyle.CLASSIC -> Unit
			}
		}
	}

	// Without the controls the layer itself has the focus, so the keys still come here
	val hidden = !controls.visible && controls.panel == null
	LaunchedEffect(hidden) {
		if (hidden) {
			withFrameNanos { }
			layerFocus.tryRequestFocus()
		}
	}

	// When a focused button goes away (a panel opens, the next episode has no Next button) and nothing in the layer
	// took the focus, the layer takes it back: the keys only come here while something in it has the focus
	LaunchedEffect(layerHasFocus) {
		if (!layerHasFocus) {
			repeat(FOCUS_CHECK_FRAMES) { withFrameNanos { } }
			if (!layerHasFocus) layerFocus.tryRequestFocus()
		}
	}

	// The controls hide a while after the last key press, but not while the video is paused or a panel is open
	LaunchedEffect(controls.visible, controls.panel, controls.interaction, controls.scrubMs, media.playing) {
		if (controls.visible && controls.panel == null && controls.scrubMs == null && media.playing) {
			delay(controller.hideDelayMs)
			controller.hideControls()
		}
	}

	// The Ember look shows what plays over the video once it stayed paused for a moment
	if (controller.style == HomeStyle.EMBER) {
		LaunchedEffect(hidden, media.paused) {
			if (hidden && media.paused) {
				delay(PAUSED_INFO_DELAY_MS)
				controller.showPausedInfo()
			}
		}
	}
}
