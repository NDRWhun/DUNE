package org.jellyfin.androidtv.ui.home.looks.ember

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreview
import org.jellyfin.androidtv.ui.home.looks.shared.LogoOrTitle
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.rememberDebounced

/**
 * A title in a row. It is a 2:3 poster, and grows into a 16:9 tile with the backdrop, the title logo and the
 * badges while it is the current title of the focused row. In a Top 10 row its rank stands before it.
 */
@Composable
internal fun EmberItemTile(
	item: LookItem,
	extras: EmberTileExtras,
	expanded: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val width by animateDpAsState(
		targetValue = if (expanded) EmberDimens.ExpandedWidth else EmberDimens.PosterWidth,
		animationSpec = tween(EMBER_EXPAND_MILLIS, easing = EaseOut),
		label = "tile width",
	)
	val rank = extras.rank
	val numeralWidth = rank?.let(::emberNumeralWidth)
	val tileStart = numeralWidth?.let { it + EmberDimens.NumeralGap } ?: 0.dp

	// The whole tile takes focus, so a Top 10 row scrolls its rank into view too
	Box(
		modifier = modifier
			.size(width = tileStart + width, height = EmberDimens.TileHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick),
	) {
		if (rank != null && numeralWidth != null) {
			EmberNumeral(rank, Modifier.size(numeralWidth, EmberDimens.TileHeight))
		}

		EmberTileArt(
			item = item,
			expanded = expanded,
			focused = focused,
			badges = extras.badges,
			modifier = Modifier
				.offset(x = tileStart)
				.size(width, EmberDimens.TileHeight),
		)
	}
}

@Composable
private fun EmberTileArt(
	item: LookItem,
	expanded: Boolean,
	focused: Boolean,
	badges: List<EmberBadge>,
	modifier: Modifier,
) {
	val outline = animateFloatAsState(if (focused) 1f else 0f, tween(EMBER_FOCUS_MILLIS), label = "outline")
	// The backdrop, logo and badges only load when focus rests on the tile, so moving quickly along a row
	// doesn't load them for every title on the way
	val settled = rememberDebounced(expanded)
	val art = animateFloatAsState(
		targetValue = if (expanded && settled) 1f else 0f,
		animationSpec = tween(EMBER_EXPAND_MILLIS, easing = EaseOut),
		label = "art",
	)

	Box(
		modifier = modifier.drawWithContent {
			drawContent()
			drawEmberOutline(outline.value, EmberDimens.TileRadius)
		},
	) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.clip(EmberTileShape)
				.background(EmberColors.Placeholder),
		) {
			EmberPoster(item, Modifier.fillMaxSize())

			if (art.value > 0f) {
				// Laid out at the full width, so the tile reveals it while it grows
				EmberExpandedArt(
					item = item,
					badges = badges,
					preview = expanded && focused,
					modifier = Modifier
						.fillMaxHeight()
						.wrapContentWidth(Alignment.Start, unbounded = true)
						.width(EmberDimens.ExpandedWidth)
						.graphicsLayer { alpha = art.value },
				)
			}

			item.progress?.let { progress ->
				EmberProgress(progress, Modifier.align(Alignment.BottomStart))
			}
		}
	}
}

@Composable
private fun EmberPoster(item: LookItem, modifier: Modifier) {
	val poster = item.emberPoster
	var failed by remember(poster) { mutableStateOf(false) }

	if (poster != null && !failed) {
		LookImage(
			image = poster,
			size = EmberDimens.PosterSize,
			modifier = modifier,
			contentDescription = item.title,
			onError = { failed = true },
		)
	} else {
		Box(
			contentAlignment = Alignment.Center,
			modifier = modifier.padding(PosterTitlePadding),
		) {
			Text(
				text = item.title,
				style = EmberText.PosterTitle,
				maxLines = POSTER_TITLE_LINES,
				overflow = TextOverflow.Ellipsis,
			)
		}
	}
}

private val PosterTitlePadding = 8.dp
private const val POSTER_TITLE_LINES = 3

/**
 * The wide picture of an expanded tile (see [emberWideImage]), with the logo at the bottom left and the badges at
 * the bottom right. A Thumb image shows the title by itself, so it gets no logo. A title without a wide picture,
 * or whose picture can't be loaded, gets the placeholder color, which covers the title of its poster stand-in:
 * the title shows at the bottom left instead. While [preview], the video preview of the title plays over the
 * picture.
 */
@Composable
private fun EmberExpandedArt(
	item: LookItem,
	badges: List<EmberBadge>,
	preview: Boolean,
	modifier: Modifier,
) {
	Box(modifier = modifier) {
		val wide = item.emberWideImage
		var failed by remember(wide) { mutableStateOf(false) }
		val shown = wide?.takeUnless { failed }
		if (shown != null) {
			LookImage(
				image = shown,
				size = EmberDimens.ExpandedSize,
				modifier = Modifier.fillMaxSize(),
				onError = { failed = true },
			)
		} else {
			Box(
				modifier = Modifier
					.fillMaxSize()
					.background(EmberColors.Placeholder),
			)
		}

		LookPreview(item = item, active = preview, modifier = Modifier.fillMaxSize())

		if (shown == null || !item.emberWideImageShowsTitle) {
			Box(
				modifier = Modifier
					.fillMaxSize()
					.background(TileScrimBrush),
			)

			LogoOrTitle(
				item = item,
				size = EmberDimens.LogoSize,
				titleStyle = EmberText.TileTitle,
				modifier = Modifier
					.align(Alignment.BottomStart)
					.padding(EmberDimens.LogoInset),
			)
		}

		if (badges.isNotEmpty()) {
			EmberBadges(
				badges = badges,
				modifier = Modifier
					.align(Alignment.BottomEnd)
					.padding(EmberDimens.BadgeInset),
			)
		}
	}
}

private const val SCRIM_START = 0.45f
private val TileScrimBrush = Brush.verticalGradient(SCRIM_START to Color.Transparent, 1f to EmberColors.TileScrim)

@Composable
private fun EmberProgress(progress: Float, modifier: Modifier) {
	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(EmberDimens.ProgressHeight)
			.background(EmberColors.ProgressTrack),
	) {
		Box(
			modifier = Modifier
				.fillMaxHeight()
				.fillMaxWidth(progress.coerceIn(0f, 1f))
				.background(EmberColors.Accent),
		)
	}
}

@Composable
private fun EmberBadges(badges: List<EmberBadge>, modifier: Modifier) {
	Row(
		horizontalArrangement = Arrangement.spacedBy(BadgeSpacing),
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier,
	) {
		badges.forEach { badge -> EmberBadgeChip(badge) }
	}
}

@Composable
private fun EmberBadgeChip(badge: EmberBadge) {
	val topTen = badge == EmberBadge.TOP_TEN

	Row(
		horizontalArrangement = Arrangement.spacedBy(BadgeDotGap),
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.background(if (topTen) EmberColors.Accent else EmberColors.Chip, BadgeShape)
			.padding(horizontal = BadgePaddingHorizontal, vertical = BadgePaddingVertical),
	) {
		if (badge == EmberBadge.NEW_EPISODES) {
			Box(
				modifier = Modifier
					.size(BadgeDot)
					.background(EmberColors.Accent, CircleShape),
			)
		}

		Text(
			text = stringResource(badge.label),
			style = if (topTen) EmberText.Badge.copy(fontWeight = FontWeight.Bold) else EmberText.Badge,
			maxLines = 1,
		)
	}
}

private val EmberBadge.label: Int
	get() = when (this) {
		EmberBadge.NEW_EPISODES -> R.string.ember_badge_new_episodes
		EmberBadge.RECENTLY_ADDED -> R.string.ember_badge_recently_added
		EmberBadge.TOP_TEN -> R.string.ember_badge_top_ten
	}

private val BadgeShape = RoundedCornerShape(4.dp)
private val BadgeSpacing = 6.dp
private val BadgeDot = 6.dp
private val BadgeDotGap = 5.dp
private val BadgePaddingHorizontal = 6.dp
private val BadgePaddingVertical = 3.dp

/**
 * The rank of a Top 10 title: a numeral as tall as the poster, filled with the background and outlined in grey.
 */
@Composable
private fun EmberNumeral(rank: Int, modifier: Modifier) {
	val resolver = LocalFontFamilyResolver.current
	// Bebas Neue once it is downloaded, the system font until then
	val typeface = remember(resolver) { resolver.resolve(LookFonts.BebasNeue) }
	val text = rank.toString()

	Spacer(
		modifier = modifier.drawWithCache {
			val stroke = NumeralStroke.toPx()
			val path = numeralPath(text, typeface.value as? Typeface ?: Typeface.DEFAULT, size, stroke / 2)
			val style = Stroke(width = stroke, join = StrokeJoin.Round)

			onDrawBehind {
				drawPath(path, EmberColors.Background)
				drawPath(path, EmberColors.NumeralOutline, style = style)
			}
		},
	)
}

private val NumeralStroke = 2.dp

/**
 * Text size to read the numeral's outline at, before it is scaled to its box.
 */
private const val NUMERAL_TEXT_SIZE = 200f

/**
 * The outline of a numeral, scaled to the height of [box] and aligned to its right. A numeral wider than the box
 * (in a wide fallback font) is narrowed to fit, so the row has the same layout with any font.
 *
 * @param inset room for half the outline's width on every side
 */
@Suppress("DEPRECATION") // computeBounds(RectF) needs Android 14
private fun numeralPath(text: String, typeface: Typeface, box: Size, inset: Float): Path {
	val glyphs = android.graphics.Path()
	Paint().apply {
		this.typeface = typeface
		textSize = NUMERAL_TEXT_SIZE
	}.getTextPath(text, 0, text.length, 0f, 0f, glyphs)

	val bounds = RectF()
	glyphs.computeBounds(bounds, true)
	val width = box.width - inset * 2
	val height = box.height - inset * 2
	if (bounds.isEmpty || width <= 0f || height <= 0f) return Path()

	val scaleY = height / bounds.height()
	val scaleX = minOf(scaleY, width / bounds.width())
	glyphs.transform(
		Matrix().apply {
			setTranslate(-bounds.left, -bounds.top)
			postScale(scaleX, scaleY)
			postTranslate(box.width - inset - bounds.width() * scaleX, inset)
		},
	)
	return glyphs.asComposePath()
}

/**
 * A library in the row of libraries: its 16:9 picture, or its name.
 */
@Composable
internal fun EmberLibraryTile(
	library: LookLibrary,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val outline = animateFloatAsState(if (focused) 1f else 0f, tween(EMBER_FOCUS_MILLIS), label = "outline")
	val image = library.image
	var failed by remember(image) { mutableStateOf(false) }

	Box(
		modifier = modifier
			.size(EmberDimens.ExpandedSize)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.drawWithContent {
				drawContent()
				drawEmberOutline(outline.value, EmberDimens.TileRadius)
			}
			.clip(EmberTileShape)
			.background(EmberColors.Placeholder),
	) {
		if (image != null && !failed) {
			LookImage(
				image = image,
				size = EmberDimens.ExpandedSize,
				modifier = Modifier.fillMaxSize(),
				contentDescription = library.name,
				onError = { failed = true },
			)
		} else {
			Text(
				text = library.name,
				style = EmberText.TileTitle,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier
					.align(Alignment.BottomStart)
					.padding(EmberDimens.LogoInset),
			)
		}
	}
}
