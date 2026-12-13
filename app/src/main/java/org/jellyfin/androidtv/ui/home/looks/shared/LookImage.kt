package org.jellyfin.androidtv.ui.home.looks.shared

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.sdk.api.client.ApiClient
import kotlin.math.ceil

/**
 * Draws server images for the looks. The app loads them with Coil; screenshot tests draw generated images
 * instead, so they need no network.
 */
@Stable
interface LookImageSource {
	/**
	 * Draws [image], requested from the server at [size] pixels. Calls [onError] when it can't be loaded.
	 */
	@Composable
	fun Image(
		image: JellyfinImage,
		size: IntSize,
		contentDescription: String?,
		contentScale: ContentScale,
		alignment: Alignment,
		modifier: Modifier,
		onError: () -> Unit,
	)

	/**
	 * Starts loading [image] at [size] pixels in the background, so it shows right away when it is drawn later.
	 * [cover] is true for images that cover their box, false for images that fit in it (logos).
	 */
	fun preload(image: JellyfinImage, size: IntSize, cover: Boolean) = Unit
}

val LocalLookImageSource = staticCompositionLocalOf<LookImageSource> {
	error("No LookImageSource provided, the home looks provide one in HomeLooksFragment")
}

/**
 * Draws a server image that is shown at [size]. The image is requested at exactly that size, so a 2-3 GB TV
 * never downloads or decodes more pixels than it shows. Size the composable itself with [modifier]; [size] may
 * be larger, for example the widest size of an animated tile. Without an image only the modifier is drawn.
 */
@Composable
fun LookImage(
	image: JellyfinImage?,
	size: DpSize,
	modifier: Modifier = Modifier,
	contentDescription: String? = null,
	contentScale: ContentScale = ContentScale.Crop,
	alignment: Alignment = Alignment.Center,
	onError: () -> Unit = {},
) {
	if (image == null) {
		Box(modifier)
		return
	}

	val density = LocalDensity.current
	val requestSize = remember(size, density) { size.toRequestSize(density) }
	LocalLookImageSource.current.Image(
		image = image,
		size = requestSize,
		contentDescription = contentDescription,
		contentScale = contentScale,
		alignment = alignment,
		modifier = modifier,
		onError = onError,
	)
}

/**
 * Loads [images] in the background at the size they will be drawn at, like the next backdrops of a hero, so
 * they show without a delay. Keep the list short: a hero loads at most about 3 backdrops ahead.
 */
@Composable
fun PreloadLookImages(
	images: List<JellyfinImage>,
	size: DpSize,
	cover: Boolean = true,
) {
	val source = LocalLookImageSource.current
	val density = LocalDensity.current

	LaunchedEffect(images, size, density, cover) {
		val requestSize = size.toRequestSize(density)
		images.forEach { image -> source.preload(image, requestSize, cover) }
	}
}

/**
 * The size in pixels to request for an image shown at this size.
 */
fun DpSize.toRequestSize(density: Density) = with(density) {
	IntSize(
		width = ceil(width.toPx()).toInt().coerceAtLeast(1),
		height = ceil(height.toPx()).toInt().coerceAtLeast(1),
	)
}

/**
 * Whether an image drawn with this scale covers its bounds (and may be cropped) instead of fitting inside them.
 */
val ContentScale.covers
	get() = this == ContentScale.Crop || this == ContentScale.FillBounds ||
		this == ContentScale.FillWidth || this == ContentScale.FillHeight

/**
 * The URL of an image at [size] pixels. A covering image is requested to fill the size, so it is at least as
 * large as its bounds; a fitting image (like a logo) is requested to fit inside it.
 */
fun JellyfinImage.getLookUrl(api: ApiClient, size: IntSize, cover: Boolean): String =
	if (cover) getUrl(api, fillWidth = size.width, fillHeight = size.height)
	else getUrl(api, maxWidth = size.width, maxHeight = size.height)

/**
 * Loads images from the server with the app's Coil image loader (and its memory and disk caches).
 *
 * @param context the application context
 */
class CoilLookImageSource(
	private val context: Context,
	private val api: ApiClient,
	private val imageLoader: ImageLoader,
) : LookImageSource {
	// Scale and precision are set like AsyncImage sets them for the drawn image. A preloaded image is then
	// decoded the same way and is taken from the memory cache, instead of being decoded once more.
	private fun request(image: JellyfinImage, size: IntSize, cover: Boolean) = ImageRequest.Builder(context)
		.data(image.getLookUrl(api, size, cover))
		.size(size.width, size.height)
		.scale(if (cover) Scale.FILL else Scale.FIT)
		.precision(Precision.INEXACT)
		.build()

	override fun preload(image: JellyfinImage, size: IntSize, cover: Boolean) {
		imageLoader.enqueue(request(image, size, cover))
	}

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
		val request = remember(image, size, contentScale) { request(image, size, contentScale.covers) }

		AsyncImage(
			model = request,
			contentDescription = contentDescription,
			imageLoader = imageLoader,
			modifier = modifier,
			onError = { onError() },
			alignment = alignment,
			contentScale = contentScale,
		)
	}
}
