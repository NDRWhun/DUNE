@file:OptIn(ExperimentalFoundationApi::class)

package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import org.jellyfin.androidtv.ui.home.looks.shared.lookRowTitle
import java.time.LocalDateTime

private const val TILE_FOCUSED_SCALE = 1.08f
private const val TILE_TYPE = "tile"

/**
 * The space before the first tile, from the edge of the rail where the rows start.
 */
private val RowStartPadding = LuminaSizes.ContentStart - LuminaSizes.Rail

/**
 * A row below the hero: its title and a row of 16:9 tiles.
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
					.height(LuminaSizes.Tile.height),
			) {
				items(row.items, key = { it.id.toString() }, contentType = { TILE_TYPE }) { item ->
					LuminaTile(
						item = item,
						tileKey = tileKey(rowKey, item),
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
	tileKey: String,
	focus: LuminaFocus,
	actions: HomeLookActions,
	now: LocalDateTime,
) {
	// Each tile can take focus back when focus returns from the rail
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
			.onFocusChanged {
				if (it.isFocused) {
					focus.area = LuminaArea.ROWS
					focus.lastTile = tileKey
				}
			},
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

@Composable
private fun LuminaTileContent(
	item: LookItem,
	now: LocalDateTime,
) {
	val image = item.images.landscape
	var imageFailed by remember(image) { mutableStateOf(false) }
	val badge = remember(item, now) { luminaTileBadge(item, now) }

	Box(modifier = Modifier.fillMaxSize()) {
		if (image != null && !imageFailed) {
			LookImage(
				image = image,
				size = LuminaSizes.Tile,
				modifier = Modifier.fillMaxSize(),
				contentDescription = item.title,
				onError = { imageFailed = true },
			)
		} else {
			Text(
				text = item.title,
				style = LuminaText.TileTitle,
				textAlign = TextAlign.Center,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier
					.align(Alignment.Center)
					.padding(12.dp),
			)
		}

		if (badge != null) {
			Text(
				text = stringResource(
					when (badge) {
						LuminaBadge.NEW_EPISODE -> R.string.lumina_new_episode
						LuminaBadge.NEW_MOVIE -> R.string.lumina_new_movie
					},
				),
				style = LuminaText.Badge,
				maxLines = 1,
				modifier = Modifier
					.align(Alignment.TopStart)
					.padding(8.dp)
					.background(LuminaColors.TextPrimary, LuminaShapes.Chip)
					.padding(horizontal = 5.dp, vertical = 1.dp),
			)
		}

		val progress = item.progress
		if (progress != null && progress > 0f) {
			Box(
				modifier = Modifier
					.align(Alignment.BottomStart)
					.padding(horizontal = 10.dp, vertical = 8.dp)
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
