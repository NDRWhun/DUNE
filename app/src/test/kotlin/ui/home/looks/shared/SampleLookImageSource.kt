package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.sdk.model.api.ImageType

/**
 * Draws stand-ins for server images in screenshot tests, with text only where the images of a real server have it:
 * posters, Thumb images and logos show the title (the image tag, see [SampleLookData.image]), while backdrops and
 * episode stills are gradients without any text. A primary image wider than tall is an episode still.
 */
object SampleLookImageSource : LookImageSource {
	private val palettes = listOf(
		Color(0xFF1B2A49) to Color(0xFF5B3A8C),
		Color(0xFF0F3D3E) to Color(0xFF2E8B57),
		Color(0xFF4A1C1C) to Color(0xFFC0392B),
		Color(0xFF1D3557) to Color(0xFF457B9D),
		Color(0xFF3D2C1E) to Color(0xFFD4A373),
		Color(0xFF2B193D) to Color(0xFFE07A5F),
		Color(0xFF0B3C5D) to Color(0xFF328CC1),
		Color(0xFF2D3A3A) to Color(0xFF8AA29E),
		Color(0xFF3E1F47) to Color(0xFFFF7B54),
		Color(0xFF14213D) to Color(0xFFFCA311),
	)

	@Composable
	override fun Image(
		image: JellyfinImage,
		size: IntSize,
		contentDescription: String?,
		contentScale: ContentScale,
		alignment: Alignment,
		modifier: Modifier,
		onError: () -> Unit,
	) {
		if (image.tag == SampleLookData.BROKEN_IMAGE) {
			LaunchedEffect(image) { onError() }
			Box(modifier)
			return
		}

		// Text is sized for the size the image is drawn at
		val drawnSize = with(LocalDensity.current) { DpSize(size.width.toDp(), size.height.toDp()) }
		val (dark, light) = palettes[Math.floorMod(image.item.hashCode(), palettes.size)]
		when {
			image.type == ImageType.LOGO -> Logo(image.tag, drawnSize, alignment, modifier)
			image.type == ImageType.THUMB -> Landscape(image.tag, drawnSize, dark, light, modifier)
			image.type == ImageType.PRIMARY && !image.isStill -> Poster(image.tag, drawnSize, dark, light, modifier)
			// Backdrops and episode stills never show the title
			else -> Landscape(null, drawnSize, dark, light, modifier)
		}
	}

	private val JellyfinImage.isStill
		get() = (aspectRatio ?: 0f) > 1f

	@Composable
	private fun Poster(title: String, drawn: DpSize, dark: Color, light: Color, modifier: Modifier) = Box(
		contentAlignment = Alignment.BottomCenter,
		modifier = modifier
			.background(Brush.verticalGradient(listOf(light, dark)))
			.drawBehind {
				drawCircle(
					color = Color.White.copy(alpha = 0.18f),
					radius = size.minDimension * 0.36f,
					center = Offset(size.width * 0.5f, size.height * 0.36f),
				)
			},
	) {
		BasicText(
			text = title.uppercase(),
			style = TextStyle(
				color = Color.White,
				fontSize = (drawn.width.value * 0.1f).sp,
				fontWeight = FontWeight.Bold,
				textAlign = TextAlign.Center,
				letterSpacing = 1.sp,
			),
			maxLines = 3,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = drawn.width * 0.08f, vertical = drawn.width * 0.1f),
		)
	}

	@Composable
	private fun Landscape(title: String?, drawn: DpSize, dark: Color, light: Color, modifier: Modifier) = Box(
		contentAlignment = Alignment.BottomStart,
		modifier = modifier
			.background(Brush.linearGradient(listOf(dark, light, dark)))
			.drawBehind {
				drawCircle(
					color = Color.White.copy(alpha = 0.22f),
					radius = size.height * 0.22f,
					center = Offset(size.width * 0.72f, size.height * 0.34f),
				)
				drawRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f)))
			},
	) {
		if (title != null) {
			BasicText(
				text = title,
				style = TextStyle(
					color = Color.White,
					fontSize = (drawn.height.value * 0.11f).sp,
					fontWeight = FontWeight.Bold,
				),
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.padding(drawn.height * 0.08f),
			)
		}
	}

	@Composable
	private fun Logo(title: String, drawn: DpSize, alignment: Alignment, modifier: Modifier) = Box(
		contentAlignment = alignment,
		modifier = modifier,
	) {
		// As large as fits: two lines in the height, the longest word in the width
		val longestWord = title.split(' ').maxOf { it.length }.coerceAtLeast(1)
		val fontSize = minOf(drawn.height.value * 0.36f, drawn.width.value / (longestWord * 0.68f))

		BasicText(
			text = title.uppercase(),
			style = TextStyle(
				color = Color.White,
				fontSize = fontSize.sp,
				lineHeight = (fontSize * 1.05f).sp,
				fontWeight = FontWeight.Black,
				letterSpacing = 1.sp,
				textAlign = TextAlign.Start,
				shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), 6f),
			),
			maxLines = 2,
			overflow = TextOverflow.Clip,
			modifier = Modifier.padding(vertical = 2.dp),
		)
	}
}
