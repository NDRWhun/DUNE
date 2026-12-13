package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.DrawerState
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.ModalNavigationDrawer
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookBackHandler
import org.jellyfin.androidtv.ui.home.looks.shared.LookClock
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus

private const val HERO_KEY = "hero"

/**
 * The page scrolls itself to the section with focus (see [NocturneList]), so focus changes don't scroll it.
 */
private object NoFocusScrolling : BringIntoViewSpec {
	override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/**
 * The Nocturne home look: a slim menu rail on the left that opens into a labeled menu, a full-screen hero of
 * featured titles, and rows of wide tiles under it.
 */
@Composable
fun NocturneHome(
	state: HomeLooksState,
	actions: HomeLookActions,
	modifier: Modifier = Modifier,
) {
	val hero = remember(state.featured) { state.featured.distinctBy { it.id } }
	val rows = remember(state) { nocturneRows(state) }
	val libraries = remember(state.libraries) { nocturneLibraries(state.libraries) }
	// The menu opens when it has focus, and starts closed every time the home screen shows
	val drawerState = remember { DrawerState(DrawerValue.Closed) }
	val menu = remember { FocusRequester() }
	val page = remember { FocusRequester() }
	// Behind the open menu: a dark panel that fades into the dimmed page
	val density = LocalDensity.current
	val scrim = remember(density) {
		with(density) {
			val fade = NocturneSizes.PanelFade.toPx()
			Brush.horizontalGradient(
				0f to NocturneColors.Panel,
				NocturneSizes.PanelSolid.toPx() / fade to NocturneColors.Panel,
				1f to NocturneColors.Scrim,
				endX = fade,
			)
		}
	}

	ModalNavigationDrawer(
		drawerState = drawerState,
		scrimBrush = scrim,
		modifier = modifier
			.fillMaxSize()
			.background(NocturneColors.Background),
		drawerContent = { value ->
			NocturneMenu(
				open = value == DrawerValue.Open,
				user = state.user,
				libraries = libraries,
				hasLiveTv = state.hasLiveTv,
				home = menu,
				page = page,
				actions = actions,
			)
		},
	) {
		// When the page finishes loading while the menu is open, focus stays in the menu
		val menuOpen = drawerState.currentValue == DrawerValue.Open

		Box(modifier = Modifier.fillMaxSize()) {
			when {
				// Wait for the hero, so the page doesn't start with the rows and move them down when it comes
				hero.isNotEmpty() || (!state.loading && rows.isNotEmpty()) -> NocturneList(
					hero = hero,
					rows = rows,
					page = page,
					menu = menu,
					menuOpen = menuOpen,
					actions = actions,
				)

				state.failed -> NocturneMessage(
					message = stringResource(R.string.home_looks_error),
					onRetry = actions::retry,
					page = page,
					menu = menu,
					menuOpen = menuOpen,
				)

				!state.loading -> NocturneMessage(
					message = stringResource(R.string.home_looks_empty),
					onRetry = actions::retry,
					page = page,
					menu = menu,
					menuOpen = menuOpen,
				)
			}

			if (state.showClock) {
				LookClock(
					style = NocturneText.Clock,
					modifier = Modifier
						.align(Alignment.TopEnd)
						.padding(top = 26.dp, end = 40.dp),
				)
			}
		}
	}
}

/**
 * The hero and the rows in one list. The list shows the hero from the top of the screen and a row with focus
 * near the top, with the end of the section above it just out of view.
 *
 * Up from the top of the page goes to the menu. Back from a row goes to the top of the page, and from there to
 * the menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NocturneList(
	hero: List<LookItem>,
	rows: List<LookRow>,
	page: FocusRequester,
	menu: FocusRequester,
	menuOpen: Boolean,
	actions: HomeLookActions,
) {
	val hasHero = hero.isNotEmpty()
	val listState = rememberLazyListState()
	val scope = rememberCoroutineScope()
	val rowTop = with(LocalDensity.current) { NocturneSizes.RowTop.roundToPx() }
	val heroEntry = remember { FocusRequester() }
	val firstRow = remember { FocusRequester() }
	var hasFocus by remember { mutableStateOf(false) }
	// The list item with focus: the hero, when there is one, is the first
	var focusedIndex by remember { mutableIntStateOf(0) }

	val showItem: (Int) -> Unit = { index ->
		focusedIndex = index
		scope.launch {
			// Without a hero, the top padding of the list keeps the rows at the same height
			val offset = if (index > 0 && hasHero) -rowTop else 0
			listState.animateScrollToItem(index, offset)
		}
	}

	InitialFocus(page, ready = !menuOpen && !hasFocus)
	LookBackHandler(enabled = hasFocus) {
		if (focusedIndex == 0) {
			menu.tryRequestFocus()
		} else {
			scope.launch {
				listState.scrollToItem(0)
				(if (hasHero) heroEntry else firstRow).awaitRequestFocus()
			}
		}
	}

	CompositionLocalProvider(LocalBringIntoViewSpec provides NoFocusScrolling) {
		LazyColumn(
			state = listState,
			contentPadding = PaddingValues(top = if (hasHero) 0.dp else NocturneSizes.RowTop, bottom = 48.dp),
			verticalArrangement = Arrangement.spacedBy(NocturneSizes.RowGap),
			modifier = Modifier
				.fillMaxSize()
				.onFocusChanged { hasFocus = it.hasFocus }
				.focusRequester(page)
				.focusRestorer()
				.onPreviewKeyEvent { event ->
					event.type == KeyEventType.KeyDown &&
						event.key == Key.DirectionUp &&
						focusedIndex == 0 &&
						menu.tryRequestFocus()
				},
		) {
			if (hasHero) {
				item(key = HERO_KEY) {
					NocturneHero(
						items = hero,
						entry = heroEntry,
						actions = actions,
						modifier = Modifier.onFocusChanged { if (it.hasFocus) showItem(0) },
					)
				}
			}

			itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
				val listIndex = if (hasHero) index + 1 else index
				NocturneRow(
					row = row,
					onOpen = actions::openItem,
					modifier = Modifier.onFocusChanged { if (it.hasFocus) showItem(listIndex) },
					rowModifier = if (index == 0) Modifier.focusRequester(firstRow) else Modifier,
				)
			}
		}
	}
}

/**
 * A message instead of the page, when nothing could be loaded or there is nothing to show, with a button to
 * load everything again. Up and Back go to the menu.
 */
@Composable
private fun NocturneMessage(
	message: String,
	onRetry: () -> Unit,
	page: FocusRequester,
	menu: FocusRequester,
	menuOpen: Boolean,
) {
	val button = remember { FocusRequester() }
	var hasFocus by remember { mutableStateOf(false) }

	InitialFocus(button, ready = !menuOpen && !hasFocus)
	LookBackHandler(enabled = hasFocus) { menu.tryRequestFocus() }

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
		modifier = Modifier
			.fillMaxSize()
			.padding(start = NocturneSizes.RailWidth)
			.onFocusChanged { hasFocus = it.hasFocus }
			.focusRequester(page)
			.onPreviewKeyEvent { event ->
				event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp && menu.tryRequestFocus()
			}
			.focusGroup(),
	) {
		Text(text = message, style = NocturneText.Message)
		NocturneButton(
			text = stringResource(R.string.home_looks_retry),
			onClick = onRetry,
			modifier = Modifier.focusRequester(button),
		)
	}
}
