package org.jellyfin.androidtv.ui.home.looks.preview

import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem

/**
 * The video previews of the home screen, or null while they are off.
 */
val LocalLookPreviews = compositionLocalOf<LookPreviewController?> { null }

private const val FADE_IN_MILLIS = 400

/**
 * The muted preview of [item] while [active]. It goes right over the title's picture, under its scrims, logo and
 * texts, and fills the same box. The picture shows until the first frame of the video, and when previews are off.
 */
@OptIn(UnstableApi::class)
@Composable
fun LookPreview(
	item: LookItem,
	active: Boolean,
	modifier: Modifier = Modifier,
) {
	val previews = LocalLookPreviews.current ?: return
	val owner = remember { Any() }

	DisposableEffect(previews, owner, item.id, active) {
		if (active) previews.focus(item, owner)
		onDispose { previews.unfocus(owner) }
	}

	val state by previews.state.collectAsState()
	// The video shows here while the preview is this one's, also before its first frame: the player only renders
	// frames to a surface that is in the layout
	val player = state.player?.takeIf { state.owner === owner } ?: return
	val visible = state.visible
	val alpha by animateFloatAsState(
		targetValue = if (visible) 1f else 0f,
		animationSpec = tween(if (visible) FADE_IN_MILLIS else LookPreviewController.FADE_OUT.inWholeMilliseconds.toInt()),
		label = "preview",
	)

	Box(
		modifier = modifier
			.clipToBounds()
			.graphicsLayer { this.alpha = alpha },
	) {
		// A TextureView, unlike a SurfaceView, draws with the composables, so it fades and the masks of the looks apply
		ContentFrame(
			player = player,
			surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
			contentScale = ContentScale.Crop,
			shutter = {},
		)
	}
}
