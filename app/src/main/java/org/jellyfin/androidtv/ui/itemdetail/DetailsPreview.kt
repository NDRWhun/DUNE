package org.jellyfin.androidtv.ui.itemdetail

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.media3.datasource.HttpDataSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.preview.ApiLookPreviewSource
import org.jellyfin.androidtv.ui.home.looks.preview.ExoLookPreviewPlayer
import org.jellyfin.androidtv.ui.home.looks.preview.LocalLookPreviews
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreview
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreviewController
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreviewMemory
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.toLookItem
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * The video preview of the details screen: it plays where the screen shows the backdrop, at the top right, with
 * the same faded edges, while [UserPreferences.lookVideoPreviews] is on and the home screen is one of the looks:
 * the Classic home has no settings for previews. Like on the home screen, it starts once
 * the screen stayed open for a moment, plays from memory only, and stops after a while without a key press.
 *
 * With [UserPreferences.lookPreviewSound], the theme song stops when the preview shows, so they don't play at once.
 *
 * The details screen is a Java fragment: it calls [show] with its item, [start] when it resumes and [stop] when it
 * pauses, before another screen takes the video decoder.
 */
class DetailsPreview(
	private val fragment: Fragment,
	private val onSound: Runnable,
) : KoinComponent {
	private val userPreferences: UserPreferences by inject()
	private val api: ApiClient by inject()
	private val dataSourceFactory: HttpDataSource.Factory by inject()
	private val backgroundService: BackgroundService by inject()

	private val item = MutableStateFlow<LookItem?>(null)
	private val controller = MutableStateFlow<LookPreviewController?>(null)

	// A title that has no preview isn't tried again while the screen is open
	private val memory = LookPreviewMemory()
	private var stateJob: Job? = null

	/**
	 * The view that shows the preview, for the empty frame under the rows of the details screen.
	 */
	fun createView(context: Context): ComposeView = ComposeView(context).apply {
		setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
		// Only the video shows, the rows above it keep the focus
		isFocusable = false
		setContent { DetailsPreviewContent(item, controller, backgroundService) }
	}

	/**
	 * The title the screen shows. Movies, series, seasons and episodes have a preview, other titles none.
	 */
	fun show(baseItem: BaseItemDto) {
		item.value = baseItem.toLookItem()
	}

	fun start() {
		if (controller.value != null || !userPreferences[UserPreferences.lookVideoPreviews]) return
		if (userPreferences[UserPreferences.homeStyle] == HomeStyle.CLASSIC) return

		val sound = userPreferences[UserPreferences.lookPreviewSound]
		val volume = if (sound) userPreferences[UserPreferences.lookPreviewVolume].coerceIn(0, 100) / 100f else 0f
		val context = fragment.requireContext().applicationContext
		val previews = LookPreviewController(
			scope = fragment.lifecycleScope,
			source = ApiLookPreviewSource(api, audioChannels = if (sound) 2 else 1),
			memory = memory,
			createPlayer = { ExoLookPreviewPlayer(context, dataSourceFactory, volume) },
		)
		controller.value = previews

		// While the video shows, the backdrop behind it fades out: it would show through the faded edges of the video.
		// With sound, the theme song stops then.
		stateJob = fragment.lifecycleScope.launch {
			previews.state.collect { state ->
				backgroundService.hideBackdrop(state.visible)
				if (sound && state.visible) onSound.run()
			}
		}
	}

	/**
	 * Stops the preview and frees the player and its decoder, for the screen that opens.
	 */
	fun stop() {
		stateJob?.cancel()
		stateJob = null
		backgroundService.hideBackdrop(false)
		controller.value?.close()
		controller.value = null
	}
}

/**
 * The size and place of the backdrop on the details screen, see AppBackground.
 */
private val BackdropWidth = 650.dp
private const val BACKDROP_RATIO = 16f / 10f

@Composable
private fun DetailsPreviewContent(
	itemFlow: StateFlow<LookItem?>,
	controllerFlow: StateFlow<LookPreviewController?>,
	backgroundService: BackgroundService,
) {
	val item by itemFlow.collectAsState()
	val controller by controllerFlow.collectAsState()
	val fading by backgroundService.backdropFadingIntensity.collectAsState()
	val shown = item ?: return

	CompositionLocalProvider(LocalLookPreviews provides controller) {
		Box(modifier = Modifier.fillMaxSize()) {
			Box(
				modifier = Modifier
					.width(BackdropWidth)
					.aspectRatio(BACKDROP_RATIO)
					.align(Alignment.TopEnd)
					// The masks only cut into the video, not into what is behind it
					.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
					.drawWithContent {
						drawContent()
						// The same faded left and bottom edges as the backdrop. More is less here, like there
						if (fading > 0) {
							val horizontalFade = ((1.7f - fading) * 62f).dp.toPx()
							val verticalFade = ((1.5f - fading) * 320f).dp.toPx()
							drawRect(
								brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), endX = horizontalFade),
								blendMode = BlendMode.DstIn,
							)
							drawRect(
								brush = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), endY = verticalFade),
								blendMode = BlendMode.DstIn,
							)
						}
					},
			) {
				LookPreview(item = shown, active = true, modifier = Modifier.fillMaxSize())
			}
		}
	}
}
