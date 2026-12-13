package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.episodeLabel
import org.jellyfin.androidtv.ui.home.looks.shared.lookRowTitle
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import org.jellyfin.androidtv.util.locale

/**
 * How much a tile grows when it has focus.
 */
private const val TILE_FOCUS_SCALE = 1.05f

/**
 * How long the focus bar and title of a tile take to show.
 */
private const val TILE_FOCUS_MILLIS = 150

/**
 * Where the gradient under the name a tile shows starts, from the top of the tile.
 */
private const val TILE_NAME_SCRIM_START = 0.4f

private val TileShape = RoundedCornerShape(2.dp)

/**
 * Darkens the bottom of a tile under the name the tile shows.
 */
private val TileNameScrim = Brush.verticalGradient(
	TILE_NAME_SCRIM_START to Color.Transparent,
	1f to NocturneColors.Background.copy(alpha = 0.85f),
)

/**
 * Scrolls a row so the tile with focus starts where the first tile does: the row slides under a focus that
 * stays in place, until its end.
 *
 * @param startPx the start padding of the row, in pixels.
 */
internal class NocturneRowScrolling(private val startPx: Float) : BringIntoViewSpec {
	override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - startPx
}

/**
 * A row of the Nocturne look: its title and a row of 16:9 tiles. The tile with focus grows a little, gets a
 * purple bar under it and shows its title.
 *
 * Focus that comes to the row goes to the tile that had it last, as kept in [focus].
 *
 * @param entry put on the row of tiles, to move focus to it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NocturneRow(
	row: LookRow,
	focus: NocturneFocus,
	entry: FocusRequester,
	onOpen: (LookItem) -> Unit,
	modifier: Modifier = Modifier,
) {
	val density = LocalDensity.current
	val scrolling = remember(density) { NocturneRowScrolling(with(density) { NocturneSizes.TileGap.toPx() }) }
	val keys = remember(row.items) { row.items.map { it.id.toString() } }
	// The tiles by key, to move focus to one of them
	val tiles = remember { mutableMapOf<String, FocusRequester>() }

	Column(modifier = modifier.fillMaxWidth()) {
		Text(
			text = lookRowTitle(row),
			style = NocturneText.RowTitle,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(start = NocturneSizes.ContentStart, end = 48.dp),
		)
		Spacer(modifier = Modifier.height(8.dp))

		CompositionLocalProvider(LocalBringIntoViewSpec provides scrolling) {
			LazyRow(
				// The row starts a tile gap before the first tile, so tiles that scrolled away don't show at the
				// edge, and the menu rail stays clear of them
				contentPadding = PaddingValues(start = NocturneSizes.TileGap, end = 48.dp),
				horizontalArrangement = Arrangement.spacedBy(NocturneSizes.TileGap),
				modifier = Modifier
					.fillMaxWidth()
					.padding(start = NocturneSizes.ContentStart - NocturneSizes.TileGap)
					.focusRequester(entry)
					.focusProperties {
						onEnter = { focus.tileIndex(row.key, keys)?.let { tiles[keys[it]] }?.tryRequestFocus() }
					},
			) {
				itemsIndexed(row.items, key = { _, item -> item.id.toString() }) { index, item ->
					val key = item.id.toString()
					NocturneTile(
						item = item,
						onClick = { onOpen(item) },
						modifier = Modifier
							.focusRequester(tiles.getOrPut(key) { FocusRequester() })
							.onFocusChanged { if (it.isFocused) focus.onTileFocused(row.key, key, index) }
							// Right on the last tile stays, instead of jumping to a tile of another row
							.focusProperties { if (index == row.items.lastIndex) right = FocusRequester.Cancel },
					)
				}
			}
		}
	}
}

/**
 * A 16:9 tile. The tile with focus grows a little, and a purple bar and a line that names it show under it.
 *
 * The line never names the tile a second time (see [NocturneTilePicture]): for an episode it gives the episode's own
 * name, and a title in text on the tile makes way for it while the tile has focus. When the tile keeps showing the
 * name, in a Thumb picture or a logo, the line stays empty, so only the bar shows.
 */
@Composable
private fun NocturneTile(
	item: LookItem,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	val focus by animateFloatAsState(
		targetValue = if (focused) 1f else 0f,
		animationSpec = tween(TILE_FOCUS_MILLIS),
		label = "NocturneTileFocus",
	)
	val label = item.episodeLabel()
	var logoFailed by remember(item.images.logo) { mutableStateOf(false) }
	// Unless it names the episode, the line under the tile repeats the name on the tile
	val captionRepeatsName = item.nocturneEpisodeName == null
	// A Thumb picture and a logo keep naming the tile while it has focus, unlike a title in text
	val nameStaysOnTile = item.images.landscapeShowsTitle || (item.images.logo != null && !logoFailed)
	val showCaption = !(captionRepeatsName && nameStaysOnTile)

	Column(modifier = Modifier.width(NocturneSizes.Tile.width)) {
		Card(
			onClick = onClick,
			modifier = modifier.size(NocturneSizes.Tile),
			shape = CardDefaults.shape(TileShape),
			colors = CardDefaults.colors(containerColor = NocturneColors.Surface),
			scale = CardDefaults.scale(focusedScale = TILE_FOCUS_SCALE),
			border = CardDefaults.border(focusedBorder = Border.None),
			interactionSource = interactionSource,
		) {
			NocturneTilePicture(
				item = item,
				label = label,
				textAlpha = { if (captionRepeatsName) 1f - focus else 1f },
				logoFailed = logoFailed,
				onLogoFailed = { logoFailed = true },
			)
		}

		Spacer(modifier = Modifier.height(7.dp))
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(2.dp)
				.graphicsLayer {
					alpha = focus
					scaleX = TILE_FOCUS_SCALE * focus
				}
				.background(NocturneColors.Accent),
		)
		Spacer(modifier = Modifier.height(6.dp))
		Text(
			text = item.nocturneTileCaption(label, labelOnTile = !item.images.landscapeShowsTitle),
			style = NocturneText.TileCaption,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			// Hidden rather than left out, so every tile keeps the same height
			modifier = Modifier.graphicsLayer { alpha = if (showCaption) focus else 0f },
		)
	}
}

/**
 * The picture of a tile, with the progress of a started item along its bottom.
 *
 * A Thumb picture shows the title. Other pictures, like backdrops and episode stills, don't, so the tile names the
 * item itself (see [NocturneTileName]), with the season and episode [label] of an episode.
 *
 * @param textAlpha the alpha of the texts of that name.
 * @param logoFailed whether the item's logo could not be loaded, so the tile names it in text instead.
 */
@Composable
private fun NocturneTilePicture(
	item: LookItem,
	label: String?,
	textAlpha: () -> Float,
	logoFailed: Boolean,
	onLogoFailed: () -> Unit,
) {
	val namesItself = !item.images.landscapeShowsTitle

	Box(modifier = Modifier.fillMaxSize()) {
		if (!namesItself) {
			// Shows when the Thumb picture can't be loaded
			Text(
				text = item.title,
				style = NocturneText.TilePlaceholder,
				textAlign = TextAlign.Center,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier
					.align(Alignment.Center)
					.padding(12.dp),
			)
		}
		LookImage(
			image = item.images.landscape,
			size = NocturneSizes.Tile,
			modifier = Modifier.fillMaxSize(),
		)
		if (namesItself) {
			NocturneTileName(
				item = item,
				label = label,
				textAlpha = textAlpha,
				logoFailed = logoFailed,
				onLogoFailed = onLogoFailed,
				modifier = Modifier.fillMaxSize(),
			)
		}
		item.progress?.let { progress ->
			NocturneProgress(progress, Modifier.align(Alignment.BottomStart))
		}
	}
}

/**
 * The name of an item on its tile, at the bottom left over a soft dark gradient: the title logo of the item or its
 * series, requested at the size it is drawn, or the title in capitals when there is no logo or it can't be loaded.
 * Under it, the season and episode [label] of an episode.
 *
 * @param textAlpha the alpha of the texts. A logo always shows, like the title in a Thumb picture.
 */
@Composable
private fun NocturneTileName(
	item: LookItem,
	label: String?,
	textAlpha: () -> Float,
	logoFailed: Boolean,
	onLogoFailed: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val logo = item.images.logo
	val textModifier = Modifier.graphicsLayer { alpha = textAlpha() }

	Box(
		contentAlignment = Alignment.BottomStart,
		modifier = modifier
			.background(TileNameScrim)
			.padding(NocturneSizes.TileNameInset),
	) {
		Column {
			if (logo != null && !logoFailed) {
				LookImage(
					image = logo,
					size = NocturneSizes.TileLogo,
					modifier = Modifier.size(NocturneSizes.TileLogo),
					contentDescription = item.title,
					contentScale = ContentScale.Fit,
					alignment = Alignment.BottomStart,
					onError = { onLogoFailed() },
				)
			} else {
				Text(
					text = item.title.uppercase(LocalContext.current.locale),
					style = NocturneText.TileName,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis,
					modifier = textModifier.widthIn(max = NocturneSizes.TileNameWidth),
				)
			}
			if (label != null) {
				Text(
					text = label,
					style = NocturneText.TileLabel,
					maxLines = 1,
					modifier = textModifier.padding(top = 3.dp),
				)
			}
		}
	}
}

/**
 * How much of an item was watched, along the bottom of its tile.
 */
@Composable
private fun NocturneProgress(
	progress: Float,
	modifier: Modifier = Modifier,
) {
	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(3.dp)
			.background(NocturneColors.Inactive),
	) {
		Box(
			modifier = Modifier
				.fillMaxHeight()
				.fillMaxWidth(progress.coerceIn(0f, 1f))
				.background(NocturneColors.Accent),
		)
	}
}
