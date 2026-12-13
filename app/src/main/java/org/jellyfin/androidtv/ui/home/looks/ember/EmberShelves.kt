package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import kotlinx.coroutines.flow.first
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.LOOK_META_SEPARATOR
import org.jellyfin.androidtv.ui.home.looks.shared.LookAvatar
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.PreloadLookImages
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
import org.jellyfin.androidtv.ui.home.looks.shared.episodeLabel
import org.jellyfin.androidtv.ui.home.looks.shared.lookRowTitle
import org.jellyfin.androidtv.ui.home.looks.shared.rememberDebounced
import org.jellyfin.androidtv.ui.home.looks.shared.rememberLookNow
import org.jellyfin.androidtv.ui.home.looks.shared.runtimeOrSeasons
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * Where focus is in the rows of one page. It is saved with the screen, so focus comes back to the same title
 * after opening it.
 */
@Stable
internal class EmberShelvesState(val list: LazyListState) {
	/**
	 * The key of the row that has focus, or had it last. Its current title is expanded.
	 */
	var activeKey by mutableStateOf<String?>(null)
		private set

	/**
	 * The position of the active row, for when that row leaves the page: the row that takes its place becomes
	 * the active one.
	 */
	private var activeIndex by mutableIntStateOf(0)

	/**
	 * The current title of each row, the one that has focus or had it last, by its key: it stays the current one
	 * when the row reloads in another order.
	 */
	private val currentKeys = mutableStateMapOf<String, String>()

	/**
	 * The position of the current title of each row, for when that title leaves the row.
	 */
	private val currentIndexes = mutableStateMapOf<String, Int>()

	/**
	 * Goes up when [goToTop] changes the current titles without moving focus, so the rows scroll to them.
	 */
	var resets by mutableIntStateOf(0)
		private set

	/**
	 * The first title of the first row, for Back.
	 */
	val firstTile = FocusRequester()

	private val requesters = mutableMapOf<String, FocusRequester>()

	/**
	 * The requester of a row's current title.
	 */
	fun requester(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

	/**
	 * The index of the current title of [shelf].
	 */
	fun index(shelf: EmberShelf): Int {
		val keys = shelf.itemKeys
		val index = currentKeys[shelf.key]?.let { keys.indexOf(it) } ?: -1
		return if (index >= 0) index else (currentIndexes[shelf.key] ?: 0).coerceIn(0, maxOf(keys.lastIndex, 0))
	}

	/**
	 * The active row, or the row in its place when the active one went away.
	 */
	fun activeKey(shelves: List<EmberShelf>): String? =
		activeKey?.takeIf { key -> shelves.any { it.key == key } }
			?: shelves.getOrNull(activeIndex.coerceAtMost(shelves.lastIndex))?.key

	/**
	 * Whether the first title of the first row is the current one.
	 */
	fun isAtTop(shelves: List<EmberShelf>): Boolean {
		val first = shelves.firstOrNull() ?: return true
		return activeKey(shelves) == first.key && index(first) == 0
	}

	fun onFocused(shelf: EmberShelf, row: Int, index: Int) {
		activeKey = shelf.key
		activeIndex = row
		currentIndexes[shelf.key] = index
		shelf.itemKeys.getOrNull(index)?.let { currentKeys[shelf.key] = it }
	}

	/**
	 * Scrolls back to the first row and focuses its first title. Returns false when that didn't work.
	 */
	suspend fun goToTop(shelves: List<EmberShelf>): Boolean {
		val first = shelves.firstOrNull() ?: return false
		onFocused(first, row = 0, index = 0)
		resets++
		list.scrollToItem(0)
		// The first row scrolls to its first title too, see KeepCurrentVisible
		return firstTile.awaitRequestFocus(TOP_FOCUS_FRAMES)
	}

	companion object {
		private const val TOP_FOCUS_FRAMES = 30
		private const val ACTIVE = "active"
		private const val ACTIVE_INDEX = "activeIndex"
		private const val KEY = "key:"
		private const val INDEX = "index:"

		fun saver(list: LazyListState) = mapSaver(
			save = { state: EmberShelvesState ->
				buildMap<String, Any?> {
					state.activeKey?.let { put(ACTIVE, it) }
					put(ACTIVE_INDEX, state.activeIndex)
					state.currentKeys.forEach { (row, key) -> put(KEY + row, key) }
					state.currentIndexes.forEach { (row, index) -> put(INDEX + row, index) }
				}
			},
			restore = { saved ->
				EmberShelvesState(list).apply {
					activeKey = saved[ACTIVE] as? String
					activeIndex = saved[ACTIVE_INDEX] as? Int ?: 0
					saved.forEach { (name, value) ->
						when {
							name.startsWith(KEY) && value is String -> currentKeys[name.removePrefix(KEY)] = value
							name.startsWith(INDEX) && value is Int -> currentIndexes[name.removePrefix(INDEX)] = value
						}
					}
				}
			},
		)
	}
}

@Composable
internal fun rememberEmberShelvesState(): EmberShelvesState {
	val list = rememberLazyListState()
	return rememberSaveable(list, saver = EmberShelvesState.saver(list)) { EmberShelvesState(list) }
}

/**
 * Focus targets outside the rows: the menu item of the page (up from the first row) and the content entry
 * point (the active row's current title, down from the menu).
 */
@Immutable
internal data class EmberShelfLinks(
	val menu: FocusRequester,
	val content: FocusRequester,
)

/**
 * What every row needs, shared to keep their parameter lists short.
 */
@Stable
private class EmberRows(
	val shelves: List<EmberShelf>,
	val state: EmberShelvesState,
	val links: EmberShelfLinks,
	val actions: HomeLookActions,
	val badges: EmberBadgeSource,
	val now: LocalDateTime,
) {
	val activeKey = state.activeKey(shelves)

	/**
	 * The requesters of the title at [item] in [row]: its row's (it is the row's current title), the content's (in
	 * the active row) and the first title's.
	 */
	fun requesters(row: EmberRowFocus, item: Int): List<FocusRequester> = buildList {
		if (item == row.current) {
			add(state.requester(row.shelf.key))
			if (row.shelf.key == activeKey) add(links.content)
		}
		if (row.index == 0 && item == 0) add(state.firstTile)
	}

	fun onFocused(row: EmberRowFocus, item: Int) = state.onFocused(row.shelf, row.index, item)

	/**
	 * Up and Down go to the current title of the row above or below (or up to the menu), so every row keeps its
	 * place.
	 */
	fun onKey(event: KeyEvent, row: EmberRowFocus, item: Int): Boolean {
		if (event.type != KeyEventType.KeyDown) return false

		return when (event.key) {
			Key.DirectionUp -> if (row.index == 0) links.menu.tryRequestFocus() else focusRow(row.index - 1)
			Key.DirectionDown -> focusRow(row.index + 1)
			// There is no rail in this look. Left stops at the first title and Right at the last one, instead of
			// jumping to a row that scrolled away.
			Key.DirectionLeft -> item == 0
			Key.DirectionRight -> item == row.shelf.itemKeys.lastIndex
			else -> false
		}
	}

	private fun focusRow(index: Int): Boolean {
		val shelf = shelves.getOrNull(index) ?: return false
		return state.requester(shelf.key).tryRequestFocus()
	}
}

/**
 * A row and the index of its current title.
 */
@Immutable
private data class EmberRowFocus(
	val shelf: EmberShelf,
	val index: Int,
	val current: Int,
)

/**
 * The focus handling of the title at [item] in [row].
 */
private fun Modifier.emberTileFocus(rows: EmberRows, row: EmberRowFocus, item: Int): Modifier =
	rows.requesters(row, item)
		.fold(this) { modifier, requester -> modifier.focusRequester(requester) }
		.onFocusChanged { if (it.isFocused) rows.onFocused(row, item) }
		.onKeyEvent { event -> rows.onKey(event, row, item) }

/**
 * The rows of a page. The focused row always sits right under the menu, with its focused title at the left;
 * the rows above it scroll away and the next row peeks in at the bottom.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EmberShelves(
	shelves: List<EmberShelf>,
	state: EmberShelvesState,
	links: EmberShelfLinks,
	actions: HomeLookActions,
	badges: EmberBadgeSource,
) {
	val density = LocalDensity.current
	val rowPivot = remember(density) {
		EmberPivot(with(density) { (EmberDimens.RowTitleTop + EmberDimens.RowTitleHeight).toPx() })
	}
	val rows = EmberRows(shelves, state, links, actions, badges, rememberLookNow())

	CompositionLocalProvider(LocalBringIntoViewSpec provides rowPivot) {
		LazyColumn(
			state = state.list,
			contentPadding = PaddingValues(top = EmberDimens.RowTitleTop, bottom = EmberDimens.ListBottom),
			modifier = Modifier.fillMaxSize(),
		) {
			itemsIndexed(
				items = shelves,
				key = { _, shelf -> shelf.key },
				contentType = { _, shelf -> shelf::class },
			) { index, shelf ->
				EmberShelfRow(shelf, index, rows)
			}
		}
	}
}

@Composable
private fun EmberShelfRow(shelf: EmberShelf, index: Int, rows: EmberRows) {
	val title = when (shelf) {
		is EmberItemShelf -> lookRowTitle(shelf.row)
		is EmberLibraryShelf -> stringResource(R.string.lbl_my_media)
		// The user's name stands in its place
		is EmberProfileShelf -> null
	}

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.height(if (shelf is EmberProfileShelf) EmberDimens.ProfileHeight else EmberDimens.RowHeight),
	) {
		if (title != null) {
			Text(
				text = title,
				style = EmberText.RowTitle,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier
					.padding(horizontal = EmberDimens.Margin)
					.height(EmberDimens.RowTitleHeight),
			)
		}

		when (shelf) {
			is EmberItemShelf -> EmberItemRow(shelf, index, rows)
			is EmberLibraryShelf -> EmberLibraryRow(shelf, index, rows)
			is EmberProfileShelf -> EmberProfileRow(shelf, index, rows)
		}
	}
}

@Composable
private fun EmberItemRow(shelf: EmberItemShelf, index: Int, rows: EmberRows) {
	val items = shelf.items
	val current = rows.state.index(shelf)
	val focus = EmberRowFocus(shelf, index, current)
	val active = shelf.key == rows.activeKey
	val rowState = rememberLazyListState()
	KeepCurrentVisible(rowState, current, rows.state.resets)

	EmberTileRow(rowState, current = current, active = active) {
		itemsIndexed(items, key = { _, item -> item.id.toString() }) { itemIndex, item ->
			val expanded = active && itemIndex == current
			EmberItemTile(
				item = item,
				extras = EmberTileExtras(
					rank = if (shelf.ranked) itemIndex + 1 else null,
					badges = if (expanded) rows.badges.badges(item, rows.now) else emptyList(),
				),
				expanded = expanded,
				onClick = { rows.actions.openItem(item) },
				modifier = Modifier.emberTileFocus(rows, focus, itemIndex),
			)
		}
	}

	val item = items.getOrNull(current)
	if (active && item != null) {
		EmberDetails(
			item = item,
			modifier = Modifier
				.padding(start = EmberDimens.Margin, top = EmberDimens.DetailsGap)
				.width(EmberDimens.DetailsWidth),
		)
		PreloadAhead(items, current)
	}
}

@Composable
private fun EmberLibraryRow(shelf: EmberLibraryShelf, index: Int, rows: EmberRows) {
	val libraries = shelf.libraries
	val current = rows.state.index(shelf)
	val focus = EmberRowFocus(shelf, index, current)
	val rowState = rememberLazyListState()
	KeepCurrentVisible(rowState, current, rows.state.resets)

	EmberTileRow(rowState) {
		itemsIndexed(libraries, key = { _, library -> library.id.toString() }) { itemIndex, library ->
			EmberLibraryTile(
				library = library,
				onClick = { rows.actions.openLibrary(library) },
				modifier = Modifier.emberTileFocus(rows, focus, itemIndex),
			)
		}
	}
}

/**
 * The top of the My page: the user's avatar, and their name over the buttons. The name takes the place of a row
 * title, so the buttons sit where the tiles of a row start: the page doesn't scroll when they take focus (see
 * [EmberPivot]), and the avatar stays in view.
 */
@Composable
private fun EmberProfileRow(shelf: EmberProfileShelf, index: Int, rows: EmberRows) {
	val focus = EmberRowFocus(shelf, index, rows.state.index(shelf))

	Row(
		horizontalArrangement = Arrangement.spacedBy(EmberDimens.ProfileGap),
		modifier = Modifier.padding(start = EmberDimens.Margin),
	) {
		LookAvatar(
			user = shelf.user,
			size = EmberDimens.ProfileAvatarSize,
			modifier = Modifier
				.size(EmberDimens.ProfileAvatarSize)
				.clip(RoundedCornerShape(EmberDimens.ProfileAvatarRadius))
				.background(EmberColors.Accent),
		)

		Column {
			Text(
				text = shelf.user?.name.orEmpty(),
				style = EmberText.ProfileName,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.height(EmberDimens.RowTitleHeight),
			)

			Row(horizontalArrangement = Arrangement.spacedBy(EmberDimens.ProfileButtonGap)) {
				EmberProfileButton.entries.forEachIndexed { buttonIndex, button ->
					EmberPill(
						text = stringResource(button.label),
						selected = true,
						onClick = {
							when (button) {
								EmberProfileButton.CHANGE_AVATAR -> rows.actions.changeAvatar()
								EmberProfileButton.SWITCH_USER -> rows.actions.switchUser()
							}
						},
						modifier = Modifier.emberTileFocus(rows, focus, buttonIndex),
					)
				}
			}
		}
	}
}

/**
 * A row of tiles that keeps its focused tile at the left margin.
 *
 * A row whose focused title grows ([current], while [active]) scrolls to that title by its index. Scrolling by the
 * distance to the tile, worked out when focus moves, overshoots to the right and springs back: the tile that had
 * focus shrinks at the same time and pulls the new one further left.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmberTileRow(
	state: LazyListState,
	current: Int? = null,
	active: Boolean = false,
	content: LazyListScope.() -> Unit,
) {
	val density = LocalDensity.current
	val tilePivot = remember(density, current != null) {
		if (current != null) EmberNoScroll else EmberPivot(with(density) { EmberDimens.Margin.toPx() })
	}

	if (current != null) {
		val focused by rememberUpdatedState(active)
		val poster = with(density) { EmberDimens.PosterWidth.toPx() }
		LaunchedEffect(state, current) {
			if (focused) state.followTile(current, poster)
		}
	}

	CompositionLocalProvider(LocalBringIntoViewSpec provides tilePivot) {
		LazyRow(
			state = state,
			contentPadding = PaddingValues(start = EmberDimens.Margin, end = EmberDimens.RowEnd),
			horizontalArrangement = Arrangement.spacedBy(EmberDimens.TileGap),
			modifier = Modifier
				.fillMaxWidth()
				.height(EmberDimens.TileHeight),
			content = content,
		)
	}
}

/**
 * Scrolls the row until the tile [index] sits at the start, frame by frame. Each frame it looks where the tile is
 * now and how much the tiles before it still shrink back to posters of [poster] pixels, and moves part of the way
 * to where the tile will end up. So it never passes that point, unlike a scroll by a distance worked out once.
 */
private suspend fun LazyListState.followTile(index: Int, poster: Float) {
	repeat(FOLLOW_MAX_FRAMES) {
		val items = layoutInfo.visibleItemsInfo
		val tile = items.firstOrNull { it.index == index }
		if (tile == null) {
			scrollToItem(index)
			return
		}
		// Where the tile ends up once the tiles before it are posters again
		val shrinking = items.filter { it.index < index }.sumOf { (it.size - poster).coerceAtLeast(0f).toDouble() }
		val distance = tile.offset - shrinking.toFloat()
		if (abs(distance) < 1f && shrinking < 1.0) {
			if (tile.offset != 0) scrollBy(tile.offset.toFloat())
			return
		}
		// At the end of the row the tile can't get to the start: stop once the row doesn't move any more
		if (scrollBy(distance * FOLLOW_STEP) == 0f && shrinking < 1.0) return
		withFrameNanos { }
	}
}

// Part of the distance left that the row moves each frame, and how long it follows a tile at most (2 seconds)
private const val FOLLOW_STEP = 0.3f
private const val FOLLOW_MAX_FRAMES = 120

/**
 * Scrolls a row to its current title when that title isn't on screen: when the row shows up, and after Back
 * reset it to the first title ([resets]). Focus moves don't need it: the focused title scrolls into place by
 * itself.
 */
@Composable
private fun KeepCurrentVisible(state: LazyListState, current: Int, resets: Int) {
	val target by rememberUpdatedState(current)

	LaunchedEffect(state, resets) {
		val layout = snapshotFlow { state.layoutInfo }.first { it.totalItemsCount > 0 }
		if (layout.visibleItemsInfo.none { it.index == target }) state.scrollToItem(target)
	}
}

/**
 * The details of the current title under its row: the meta line and the synopsis. They follow focus once it
 * rests for a moment.
 */
@Composable
private fun EmberDetails(item: LookItem, modifier: Modifier) {
	val shown = rememberDebounced(item)
	val meta = emberMetaParts(shown, shown.runtimeOrSeasons(), shown.episodeLabel())

	Column(
		verticalArrangement = Arrangement.spacedBy(DetailsSpacing),
		modifier = modifier,
	) {
		if (meta.isNotEmpty()) {
			Text(
				text = meta.joinToString(LOOK_META_SEPARATOR),
				style = EmberText.Meta,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
		}

		shown.overview?.let { overview ->
			Text(
				text = overview,
				style = EmberText.Synopsis,
				maxLines = SYNOPSIS_LINES,
				overflow = TextOverflow.Ellipsis,
			)
		}
	}
}

private val DetailsSpacing = 4.dp
private const val SYNOPSIS_LINES = 3

/**
 * Loads the wide pictures of the next titles of the focused row, so they show right away when focus moves on.
 */
@Composable
private fun PreloadAhead(items: List<LookItem>, current: Int) {
	val settled = rememberDebounced(current)
	val ahead = remember(items, settled) {
		items
			.drop(settled + 1)
			.take(PRELOAD_AHEAD)
			.mapNotNull { it.emberWideImage }
	}
	PreloadLookImages(ahead, EmberDimens.ExpandedSize)
}

private const val PRELOAD_AHEAD = 2
