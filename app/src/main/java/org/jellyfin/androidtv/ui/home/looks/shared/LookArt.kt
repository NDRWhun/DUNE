package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

/**
 * The name of the app as a look writes it, [height] tall. It only decorates the screen, so screen readers skip it.
 */
@Composable
internal fun LookWordmark(
	@DrawableRes wordmark: Int,
	height: Dp,
	modifier: Modifier = Modifier,
) {
	val painter = painterResource(wordmark)
	val ratio = painter.intrinsicSize.width / painter.intrinsicSize.height

	Image(
		painter = painter,
		contentDescription = null,
		modifier = modifier.size(width = height * ratio, height = height),
	)
}

/**
 * Fades this content out where [mask] is transparent, so that what lies under it shows through: only the alpha of
 * the mask counts. A hero fades into the background picture of its look this way, where a scrim in the background
 * colour would end in an edge over the picture.
 */
internal fun Modifier.alphaMask(mask: Brush): Modifier = this
	.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
	.drawWithContent {
		drawContent()
		drawRect(brush = mask, blendMode = BlendMode.DstIn)
	}
