@file:OptIn(ExperimentalFoundationApi::class)

package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.LookRowKind
import org.jellyfin.androidtv.ui.home.looks.shared.episodeLabel
import org.jellyfin.androidtv.ui.home.looks.shared.lookRowTitle
import java.time.LocalDateTime

private const val TILE_FOCUSED_SCALE = 1.08f
private const val TILE_TYPE = "tile"

/**
 * How much of a tile, from the bottom, the fade behind its name covers.
 */
private const val TILE_FADE_FRACTION = 0.5f

/**
 * The space before the first tile, from the edge of the rail where the rows start.
 */
private val RowStartPadding = LuminaSizes.ContentStart - LuminaSizes.Rail

/**
 * A row below the hero: its title and a row of 16:9 tiles. Focus that comes into the row from another row or
 * from the hero goes to the tile that had focus last in it, or to its first tile on the first visit.
 *
 * @param onFocused called when focus moves into the row, to scroll the page to it
 */
@Composable
internal fun LuminaRow(
	row: LookRow,
	rowKey: String,
	focus: LuminaFocus,
	actions: HomeLookActions,
	now: LocalDateTime,
	onFocused: () -> Unit,
) {
	val density = LocalDensity.current
	val scrollSpec = remember(density) {
		with(density) { LuminaRowScrollSpec(RowStartPadding.toPx(), LuminaSizes.ContentEnd.toPx()) }
	}
	val firstTile = row.items.firstOrNull()?.let { tileKey(rowKey, it) }

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(bottom = 28.dp)
			.onFocusChanged { if (it.hasFocus) onFocused() },
	) {
		Text(
			text = if (row.kind == LookRowKind.FAVORITES) stringResource(R.string.lumina_watchlist) else lookRowTitle(row),
			style = LuminaText.RowTitle,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(start = LuminaSizes.ContentStart, end = LuminaSizes.ContentEnd),
		)
		Spacer(modifier = Modifier.height(8.dp))

		// The row scrolls just enough to show the focused tile, whatever the TV's default scrolling is. It starts
		// at the edge of the rail, so tiles that scroll away to the left don't pass under the rail's icons.
		CompositionLocalProvider(LocalBringIntoViewSpec provides scrollSpec) {
			LazyRow(
				contentPadding = PaddingValues(start = RowStartPadding, end = LuminaSizes.ContentEnd),
				horizontalArrangement = Arrangement.spacedBy(LuminaSizes.TileGap),
				modifier = Modifier
					.padding(start = LuminaSizes.Rail)
					.fillMaxWidth()
					.height(LuminaSizes.Tile.height)
					// Up and Down go back to the tile that had focus last in the row, not the nearest one
					.focusProperties { onEnter = { focus.enterRow(rowKey, firstTile) } }
					.focusGroup(),
			) {
				items(row.items, key = { it.id.toString() }, contentType = { TILE_TYPE }) { item ->
					LuminaTile(
						item = item,
						rowKey = rowKey,
						focus = focus,
						actions = actions,
						now = now,
					)
				}
			}
		}
	}
}

/**
 * A 16:9 tile. Focus scales it up with a white border and a soft shadow.
 */
@Composable
private fun LuminaTile(
	item: LookItem,
	rowKey: String,
	focus: LuminaFocus,
	actions: HomeLookActions,
	now: LocalDateTime,
) {
	// Each tile can take focus back when focus returns from the rail or from another row
	val tileKey = tileKey(rowKey, item)
	val requester = remember { FocusRequester() }
	DisposableEffect(tileKey, requester) {
		focus.addTile(tileKey, requester)
		onDispose { focus.removeTile(tileKey, requester) }
	}

	Card(
		onClick = { actions.openItem(item) },
		modifier = Modifier
			.size(LuminaSizes.Tile)
			.focusRequester(requester)
			.onFocusChanged { if (it.isFocused) focus.onTileFocused(rowKey, tileKey) },
		shape = CardDefaults.shape(shape = LuminaShapes.Tile),
		colors = CardDefaults.colors(
			containerColor = LuminaColors.Surface,
			focusedContainerColor = LuminaColors.Surface,
		),
		scale = CardDefaults.scale(focusedScale = TILE_FOCUSED_SCALE),
		border = CardDefaults.border(
			focusedBorder = Border(
				border = BorderStroke(3.dp, LuminaColors.TextPrimary),
				shape = LuminaShapes.Tile,
			),
		),
		glow = CardDefaults.glow(focusedGlow = Glow(elevationColor = LuminaColors.TileShadow, elevation = 16.dp)),
	) {
		LuminaTileContent(item = item, now = now)
	}
}

/**
 * What a tile shows: its wide picture, its name when the picture doesn't show it, a badge for new titles and the
 * progress of a started one.
 */
@Composable
private fun LuminaTileContent(
	item: LookItem,
	now: LocalDateTime,
) {
	val image = item.images.landscape
	var imageFailed by remember(image) { mutableStateOf(false) }
	val badge = remember(item, now) { luminaTileBadge(item, now) }
	val progress = item.progress?.takeIf { it > 0f }

	Box(modifier = Modifier.fillMaxSize()) {
		if (image != null && !imageFailed) {
			LookImage(
				image = image,
				size = LuminaSizes.Tile,
				modifier = Modifier.fillMaxSize(),
				contentDescription = item.title,
				onError = { imageFailed = true },
			)
		}

		// A Thumb image usually shows the title. Backdrops and episode stills don't, and neither does a tile
		// without a picture, so the look names those tiles itself.
		if (image == null || imageFailed || !item.images.landscapeShowsTitle) {
			Box(
				modifier = Modifier
					.align(Alignment.BottomStart)
					.fillMaxWidth()
					.fillMaxHeight(TILE_FADE_FRACTION)
					.background(LuminaBrushes.TileFade),
			)
			LuminaTileName(
				item = item,
				bottom = if (progress != null) LuminaSizes.TileNameAboveProgress else LuminaSizes.TileNameBottom,
				modifier = Modifier.align(Alignment.BottomStart),
			)
		}

		if (badge != null) LuminaTileBadge(badge = badge, modifier = Modifier.align(Alignment.TopStart))
		if (progress != null) LuminaTileProgress(progress = progress, modifier = Modifier.align(Alignment.BottomStart))
	}
}

/**
 * The name of a tile whose picture doesn't show it: the title logo of the item (for an episode, of its series),
 * or else its title. An episode adds its short label, like "S2:E5", when there is room for it. The name stays in
 * the lower third of the tile and ends [bottom] above its bottom edge.
 */
@Composable
private fun LuminaTileName(
	item: LookItem,
	bottom: Dp,
	modifier: Modifier = Modifier,
) {
	val logo = item.images.logo
	var logoFailed by remember(logo) { mutableStateOf(false) }
	val label = item.episodeLabel()
	val logoSize = DpSize(LuminaSizes.TileLogoWidth, LuminaSizes.TileNameArea - bottom)
	val measurePolicy = remember(logoSize.height) { luminaTileNameMeasurePolicy(maxHeight = logoSize.height) }

	Layout(
		content = {
			if (logo != null && !logoFailed) {
				// Requested at the largest size it may take, and as wide as it is drawn, so the label follows it
				LookImage(
					image = logo,
					size = logoSize,
					modifier = Modifier.sizeIn(maxWidth = logoSize.width, maxHeight = logoSize.height),
					contentDescription = item.title,
					contentScale = ContentScale.Fit,
					alignment = Alignment.BottomStart,
					onError = { logoFailed = true },
				)
			} else {
				Text(text = item.title, style = LuminaText.TileTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
			}

			if (label != null) Text(text = label, style = LuminaText.TileLabel, maxLines = 1)
		},
		measurePolicy = measurePolicy,
		modifier = modifier.padding(start = LuminaSizes.TileNameStart, end = LuminaSizes.TileNameStart, bottom = bottom),
	)
}

/**
 * Places the name of a tile (the first child) at the bottom left, at most [maxHeight] tall, and the label of an
 * episode (the second child, if any) right after it on the same baseline. The label is left out when it would
 * leave less than half of the width to the name.
 */
private fun luminaTileNameMeasurePolicy(maxHeight: Dp) = MeasurePolicy { measurables, constraints ->
	val childConstraints = Constraints(
		maxWidth = constraints.maxWidth,
		maxHeight = maxHeight.roundToPx().coerceAtMost(constraints.maxHeight),
	)
	val gap = LuminaSizes.TileLabelGap.roundToPx()
	val label = measurables.getOrNull(1)
		?.measure(childConstraints)
		?.takeIf { it.width + gap <= constraints.maxWidth / 2 }
	val nameWidth = if (label != null) constraints.maxWidth - label.width - gap else constraints.maxWidth
	val name = measurables.first().measure(childConstraints.copy(maxWidth = nameWidth))
	val layoutHeight = maxOf(name.height, label?.height ?: 0)
	val layoutWidth = name.width + (label?.let { gap + it.width } ?: 0)

	layout(layoutWidth, layoutHeight) {
		val nameY = layoutHeight - name.height
		name.placeRelative(0, nameY)

		if (label != null) {
			val nameBaseline = name[LastBaseline]
			val labelBaseline = label[LastBaseline]
			// A logo has no baseline: the label then sits at its bottom
			val labelY = if (nameBaseline != AlignmentLine.Unspecified && labelBaseline != AlignmentLine.Unspecified) {
				nameY + nameBaseline - labelBaseline
			} else {
				layoutHeight - label.height
			}
			label.placeRelative(name.width + gap, labelY.coerceIn(0, layoutHeight - label.height))
		}
	}
}

/**
 * The "New episode" or "New movie" chip in the top left corner of a tile.
 */
@Composable
private fun LuminaTileBadge(
	badge: LuminaBadge,
	modifier: Modifier = Modifier,
) {
	Text(
		text = stringResource(
			when (badge) {
				LuminaBadge.NEW_EPISODE -> R.string.lumina_new_episode
				LuminaBadge.NEW_MOVIE -> R.string.lumina_new_movie
			},
		),
		style = LuminaText.Badge,
		maxLines = 1,
		modifier = modifier
			.padding(8.dp)
			.background(LuminaColors.TextPrimary, LuminaShapes.Chip)
			.padding(horizontal = 5.dp, vertical = 1.dp),
	)
}

/**
 * The thin progress bar at the bottom of a started title.
 */
@Composable
private fun LuminaTileProgress(
	progress: Float,
	modifier: Modifier = Modifier,
) {
	Box(
		modifier = modifier
			.padding(horizontal = LuminaSizes.TileNameStart, vertical = LuminaSizes.TileNameBottom)
			.fillMaxWidth()
			.height(3.dp)
			.clip(CircleShape)
			.background(LuminaColors.ProgressTrack),
	) {
		Box(
			modifier = Modifier
				.fillMaxWidth(progress.coerceIn(0f, 1f))
				.fillMaxHeight()
				.background(LuminaColors.TextPrimary),
		)
	}
}

/**
 * A message instead of the rows, like an error, with a button to try again.
 */
@Composable
internal fun LuminaMessage(
	message: String,
	onRetry: () -> Unit,
	focus: LuminaFocus,
) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
		modifier = Modifier
			.fillMaxWidth()
			.height(320.dp),
	) {
		Text(text = message, style = LuminaText.Message)
		Button(
			onClick = onRetry,
			modifier = Modifier
				.focusRequester(focus.message)
				.onFocusChanged { if (it.isFocused) focus.area = LuminaArea.MESSAGE },
			scale = ButtonDefaults.scale(focusedScale = 1f),
			shape = ButtonDefaults.shape(shape = LuminaShapes.Button),
			colors = ButtonDefaults.colors(
				containerColor = LuminaColors.Button,
				contentColor = LuminaColors.TextPrimary,
				focusedContainerColor = LuminaColors.TextPrimary,
				focusedContentColor = LuminaColors.Background,
				pressedContainerColor = LuminaColors.TextPrimary,
				pressedContentColor = LuminaColors.Background,
			),
		) {
			Text(text = stringResource(R.string.home_looks_retry), style = LuminaText.Button)
		}
	}
}
