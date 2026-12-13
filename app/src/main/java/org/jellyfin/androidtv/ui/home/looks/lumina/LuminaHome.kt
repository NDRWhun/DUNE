@file:OptIn(ExperimentalFoundationApi::class)

package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.DrawerState
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.ModalNavigationDrawer
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookBackHandler
import org.jellyfin.androidtv.ui.home.looks.shared.LookClock
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.LookWordmark
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
import org.jellyfin.androidtv.ui.home.looks.shared.rememberDebounced
import org.jellyfin.androidtv.ui.home.looks.shared.rememberLookNow
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import java.time.LocalDateTime

private const val FOR_YOU_KEY = "for-you"
private const val HEADER_KEY = "header"
private const val MESSAGE_KEY = "message"
private const val ROW_TYPE = "row"

/**
 * How far the page scrolls before the hero has faded out completely.
 */
private val HeroFadeDistance = 300.dp

/**
 * Where focus was on the page, to bring it back there from the rail and with Back.
 */
internal enum class LuminaArea {
	HERO,
	TABS,
	ROWS,
	MESSAGE,
}

/**
 * The focus targets of the Lumina home and where focus was last. Focus comes back into the page where it left
 * it, and goes back into the page when content that reloads takes the focused element away. Up and Down between
 * the rows come back to the tile that had focus last in a row.
 *
 * Where focus was ([area], [lastTile] and the last tile of each row) is kept in the saved state, so focus also
 * comes back to the same tile when the home screen returns from another screen, like the details of that tile.
 */
@Stable
internal class LuminaFocus(
	var area: LuminaArea = LuminaArea.HERO,
	var lastTile: String? = null,
	rowTiles: Map<String, String> = emptyMap(),
) {
	/**
	 * The page: tabs, hero and rows. Focus that enters it goes through [enterPage].
	 */
	val page = FocusRequester()

	/**
	 * PLAY in the slide the hero shows.
	 */
	val heroButton = FocusRequester()

	/**
	 * The dots of the hero, below its buttons: Left and Right there change the slide and focus stays on them.
	 */
	val heroDots = FocusRequester()

	/**
	 * True while the dots, not the buttons, had focus last: a new slide then gives focus back to them.
	 */
	var heroOnDots = false

	/**
	 * True while the hero shows dots, for more than one slide: Down from its buttons goes to them.
	 */
	var heroHasDots = false
	val selectedTab = FocusRequester()
	val railHome = FocusRequester()
	val message = FocusRequester()

	var firstTile: String? = null

	/**
	 * The key of the first row, for Down from the dots of the hero.
	 */
	var firstRow: String? = null
	var hadFocus = false
	private val tiles = mutableMapOf<String, FocusRequester>()

	/**
	 * The tile that had focus last in each row, by the key of the row.
	 */
	private val rowTiles = rowTiles.toMutableMap()

	fun addTile(key: String, requester: FocusRequester) {
		tiles[key] = requester
	}

	fun removeTile(key: String, requester: FocusRequester) {
		if (tiles[key] === requester) tiles.remove(key)
	}

	/**
	 * Remembers that the tile [tileKey] of the row [rowKey] has focus.
	 */
	fun onTileFocused(rowKey: String, tileKey: String) {
		area = LuminaArea.ROWS
		lastTile = tileKey
		rowTiles[rowKey] = tileKey
	}

	/**
	 * The tile that focus goes to when it comes into the row [rowKey] from another row or from the hero: the one
	 * that had focus last in the row, or the [first] tile of the row on the first visit.
	 */
	fun rowTile(rowKey: String, first: String?): String? = rowTiles[rowKey] ?: first

	/**
	 * Moves focus that comes into the row [rowKey] to its [rowTile]. When that tile left the row, focus goes to the
	 * [first] tile of the row, and when that isn't on screen either, it stays on the nearest tile.
	 */
	fun enterRow(rowKey: String, first: String?) {
		val tile = rowTile(rowKey, first)
		if (!focusTile(tile) && tile != first) focusTile(first)
	}

	private fun focusTile(key: String?): Boolean = key?.let { tiles[it] }?.tryRequestFocus() == true

	/**
	 * Moves focus into the first row, to the tile that had focus last there. True when a tile took it.
	 */
	fun enterFirstRow(): Boolean {
		val row = firstRow ?: return false
		val tile = rowTile(row, firstTile)
		return focusTile(tile) || (tile != firstTile && focusTile(firstTile))
	}

	/**
	 * Moves focus to the top of the page: PLAY in the hero, or the tabs when there is no hero.
	 */
	fun focusTop(): Boolean = heroButton.tryRequestFocus() || selectedTab.tryRequestFocus()

	/**
	 * Moves focus back to where it was on the page, or else to the first thing on it.
	 */
	fun enterPage() {
		val restored = when (area) {
			LuminaArea.HERO -> heroButton.tryRequestFocus()
			LuminaArea.TABS -> selectedTab.tryRequestFocus()
			LuminaArea.ROWS -> focusTile(lastTile)
			LuminaArea.MESSAGE -> message.tryRequestFocus()
		}
		if (!restored) focusFirst()
	}

	/**
	 * Moves focus to the first thing on the page: PLAY, else the first tile, the message or the tabs.
	 */
	private fun focusFirst(): Boolean = heroButton.tryRequestFocus() ||
		focusTile(firstTile) ||
		message.tryRequestFocus() ||
		selectedTab.tryRequestFocus()

	companion object {
		/**
		 * Saves the area and the last tile, then the key of each row and of its last tile, one after the other.
		 */
		val Saver = listSaver<LuminaFocus, String?>(
			save = { focus ->
				listOf(focus.area.name, focus.lastTile) + focus.rowTiles.flatMap { (row, tile) -> listOf(row, tile) }
			},
			restore = { saved ->
				LuminaFocus(
					area = saved[0]?.let { name -> LuminaArea.entries.firstOrNull { it.name == name } } ?: LuminaArea.HERO,
					lastTile = saved[1],
					rowTiles = saved.drop(2).chunked(2).mapNotNull { pair ->
						val row = pair.getOrNull(0)
						val tile = pair.getOrNull(1)
						if (row != null && tile != null) row to tile else null
					}.toMap(),
				)
			},
		)
	}
}

/**
 * The Lumina home look: a left icon rail, tabs for "For you" and up to three libraries, a full-screen hero and
 * rows of wide tiles below it.
 */
@Composable
fun LuminaHome(
	state: HomeLooksState,
	actions: HomeLookActions,
	modifier: Modifier = Modifier,
) {
	val focus = rememberSaveable(saver = LuminaFocus.Saver) { LuminaFocus() }
	val scope = rememberCoroutineScope()
	val listState = rememberLazyListState()
	// Not saved: when the home comes back from a screen opened on the rail, the rail starts closed and focus
	// goes back into the page, instead of the rail opening and closing again
	val drawerState = remember { DrawerState(DrawerValue.Closed) }
	val railOpen = drawerState.currentValue == DrawerValue.Open

	// Focusing a tab selects it. Its hero and rows show once focus stayed on it for a moment, so moving across
	// the tabs doesn't load every library on the way.
	val tabs = remember(state.libraries) { listOf<LookLibrary?>(null) + luminaTabLibraries(state.libraries) }
	var selectedTab by rememberSaveable { mutableIntStateOf(0) }
	val selected = selectedTab.coerceIn(0, tabs.lastIndex)
	val shown = rememberDebounced(selected).coerceIn(0, tabs.lastIndex)
	val shownLibrary = tabs[shown]
	val content = remember(state, shownLibrary) { state.luminaContent(shownLibrary) }

	LaunchedEffect(shownLibrary) {
		shownLibrary?.let(actions::loadLibrary)
	}

	InitialFocus(focus.page, ready = !content.loading || content.failed || content.featured.isNotEmpty())

	LookBackHandler(enabled = !railOpen) {
		if (focus.area == LuminaArea.ROWS) {
			// Back from a row goes to the top of the page first
			scope.launch {
				if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
				if (!focus.heroButton.awaitRequestFocus()) focus.focusTop()
			}
		} else {
			// Then to the rail, and from there on to the exit dialog
			focus.railHome.tryRequestFocus()
		}
	}

	// Content that reloads can take the focused tile or button away. Focus then goes back into the page instead
	// of getting lost, unless another screen took it.
	val view = LocalView.current
	var hasFocus by remember { mutableStateOf(false) }
	LaunchedEffect(hasFocus) {
		if (!hasFocus && focus.hadFocus) {
			withFrameNanos { }
			if (view.hasFocus()) focus.page.tryRequestFocus()
		}
	}

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(LuminaColors.Background)
			// The picture is plain at the top, under the fade over the rows there (see LuminaTopFade)
			.paint(
				painter = painterResource(R.drawable.lumina_background),
				sizeToIntrinsics = false,
				contentScale = ContentScale.Crop,
			)
			.onFocusChanged {
				hasFocus = it.hasFocus
				if (it.hasFocus) focus.hadFocus = true
			},
	) {
		ModalNavigationDrawer(
			drawerState = drawerState,
			scrimBrush = SolidColor(Color.Transparent),
			drawerContent = { value ->
				LuminaRail(
					open = value == DrawerValue.Open,
					state = state,
					actions = actions,
					focus = focus,
					onHome = {
						if (selected != 0 || shown != 0) {
							// "For you" replaces the page, focus waits on its tab
							selectedTab = 0
							scope.launch {
								withFrameNanos { }
								focus.selectedTab.awaitRequestFocus()
							}
						} else {
							scope.launch {
								if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
								if (!focus.heroButton.awaitRequestFocus()) focus.focusTop()
							}
						}
					},
				)
			},
		) {
			Box(modifier = Modifier.fillMaxSize()) {
				LuminaPage(
					state = state,
					content = content,
					tabs = tabs,
					selected = selected,
					shownLibrary = shownLibrary,
					tabPending = selected != shown,
					onSelectTab = { selectedTab = it },
					actions = actions,
					focus = focus,
					listState = listState,
				)
				LuminaTopFade(listState)
				LuminaRailScrim(open = railOpen)
			}
		}
	}
}

@Composable
private fun LuminaPage(
	state: HomeLooksState,
	content: LuminaContent,
	tabs: List<LookLibrary?>,
	selected: Int,
	shownLibrary: LookLibrary?,
	tabPending: Boolean,
	onSelectTab: (Int) -> Unit,
	actions: HomeLookActions,
	focus: LuminaFocus,
	listState: LazyListState,
) {
	val scope = rememberCoroutineScope()
	val density = LocalDensity.current
	val now = rememberLookNow()
	val shownKey = shownLibrary?.id?.toString() ?: FOR_YOU_KEY
	val rowTop = with(density) { LuminaSizes.FocusedRowTop.roundToPx() }
	val heroFade = with(density) { HeroFadeDistance.toPx() }
	val heroVisible by remember(listState, heroFade) {
		derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < heroFade }
	}

	SideEffect {
		focus.firstTile = content.rows.firstOrNull()?.let { row -> tileKey(rowKey(shownKey, row), row.items.first()) }
		focus.firstRow = content.rows.firstOrNull()?.let { row -> rowKey(shownKey, row) }
	}

	val message = when {
		content.rows.isNotEmpty() -> null
		content.failed -> stringResource(R.string.home_looks_error)
		!content.loading && content.featured.isEmpty() -> stringResource(R.string.home_looks_empty)
		else -> null
	}

	// The page scrolls itself when focus moves between the hero and the rows (see LuminaPageScrollSpec)
	CompositionLocalProvider(LocalBringIntoViewSpec provides LuminaPageScrollSpec) {
		LazyColumn(
			state = listState,
			contentPadding = PaddingValues(bottom = LuminaSizes.ContentEnd),
			modifier = Modifier
				.fillMaxSize()
				.focusRequester(focus.page)
				.focusProperties { onEnter = { focus.enterPage() } }
				.focusGroup(),
		) {
			item(key = HEADER_KEY, contentType = HEADER_KEY) {
				LuminaHeader(
					state = state,
					content = content,
					tabs = tabs,
					selected = selected,
					shownLibrary = shownLibrary,
					shownKey = shownKey,
					tabPending = tabPending,
					onSelectTab = onSelectTab,
					heroVisible = heroVisible,
					listState = listState,
					focus = focus,
					actions = actions,
					now = now,
				)
			}

			if (message != null) {
				item(key = MESSAGE_KEY, contentType = MESSAGE_KEY) {
					LuminaMessage(
						message = message,
						onRetry = { if (shownLibrary == null) actions.retry() else actions.loadLibrary(shownLibrary) },
						focus = focus,
					)
				}
			}

			itemsIndexed(
				items = content.rows,
				key = { _, row -> rowKey(shownKey, row) },
				contentType = { _, _ -> ROW_TYPE },
			) { index, row ->
				LuminaRow(
					row = row,
					rowKey = rowKey(shownKey, row),
					focus = focus,
					actions = actions,
					now = now,
					// The focused row moves up to the same place every time, under the (scrolled away) hero
					onFocused = { scope.launch { listState.animateScrollToItem(index + 1, -rowTop) } },
				)
			}
		}
	}
}

/**
 * The top of the page: the hero with the wordmark, the tabs (and the clock) over it, or only those when there is no
 * hero.
 */
@Composable
private fun LuminaHeader(
	state: HomeLooksState,
	content: LuminaContent,
	tabs: List<LookLibrary?>,
	selected: Int,
	shownLibrary: LookLibrary?,
	shownKey: String,
	tabPending: Boolean,
	onSelectTab: (Int) -> Unit,
	heroVisible: Boolean,
	listState: LazyListState,
	focus: LuminaFocus,
	actions: HomeLookActions,
	now: LocalDateTime,
) {
	val scope = rememberCoroutineScope()
	val hasHero = content.featured.isNotEmpty()

	Box(
		modifier = Modifier
			.fillMaxWidth()
			.height(if (hasHero) LuminaSizes.HeroHeight else LuminaSizes.TabsOnlyHeight)
			.onFocusChanged { if (it.hasFocus) scope.launch { listState.animateScrollToItem(0) } },
	) {
		if (hasHero) {
			// A new tab starts its hero from the first slide
			key(shownKey) {
				LuminaHero(
					items = content.featured,
					label = { item: LookItem -> luminaHeroLibrary(item, state.libraries, shownLibrary)?.name },
					autoAdvance = heroVisible,
					focus = focus,
					actions = actions,
					now = now,
					modifier = Modifier
						.fillMaxSize()
						.graphicsLayer { alpha = heroAlpha(listState, HeroFadeDistance.toPx()) },
				)
			}

			Box(
				modifier = Modifier
					.fillMaxWidth()
					.height(LuminaSizes.HeroTopFadeHeight)
					.graphicsLayer { alpha = heroAlpha(listState, HeroFadeDistance.toPx()) }
					.background(LuminaBrushes.HeroTop),
			)
		}

		LookWordmark(
			wordmark = R.drawable.lumina_wordmark,
			height = LuminaSizes.Wordmark,
			modifier = Modifier
				.align(Alignment.TopStart)
				.padding(start = LuminaSizes.ContentStart, top = LuminaSizes.WordmarkTop),
		)

		LuminaTabs(
			tabs = tabs,
			selected = selected,
			focusBelow = when {
				// Wait for the tab's own hero before going down into it
				tabPending -> FocusRequester.Cancel
				hasHero -> focus.heroButton
				else -> FocusRequester.Default
			},
			onSelect = onSelectTab,
			focus = focus,
			modifier = Modifier
				.align(Alignment.TopCenter)
				.padding(top = LuminaSizes.TabsTop),
		)

		if (state.showClock) {
			LookClock(
				style = LuminaText.Clock,
				modifier = Modifier
					.align(Alignment.TopEnd)
					.padding(top = LuminaSizes.TabsTop + 10.dp, end = LuminaSizes.ContentEnd),
			)
		}
	}
}

/**
 * Fades out the end of the row above the focused one at the top of the screen. It shows as the hero fades out,
 * so it never covers the tabs.
 */
@Composable
private fun LuminaTopFade(listState: LazyListState) {
	Box(
		modifier = Modifier
			.fillMaxWidth()
			.height(LuminaSizes.FocusedRowTop)
			.graphicsLayer { alpha = 1f - heroAlpha(listState, HeroFadeDistance.toPx()) }
			.background(LuminaBrushes.TopFade),
	)
}

/**
 * The hero fades out while the page scrolls down to the rows.
 */
private fun heroAlpha(listState: LazyListState, fadeDistance: Float): Float {
	if (listState.firstVisibleItemIndex > 0) return 0f
	return (1f - listState.firstVisibleItemScrollOffset / fadeDistance).coerceIn(0f, 1f)
}

private fun rowKey(shownKey: String, row: LookRow) = "$shownKey/${row.key}"

internal fun tileKey(rowKey: String, item: LookItem) = "$rowKey/${item.id}"
