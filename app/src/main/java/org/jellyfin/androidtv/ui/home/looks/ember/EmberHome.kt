package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookBackHandler
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus

/**
 * The Ember home look: a menu at the top and rows of posters, without a hero. The focused poster grows into a
 * wide tile with the title's backdrop, logo and badges, and the title's details show under its row.
 */
@Composable
fun EmberHome(
	state: HomeLooksState,
	actions: HomeLookActions,
	modifier: Modifier = Modifier,
) {
	val entries = remember(state.libraries) { emberMenuEntries(state.libraries) }
	var selectedPage by rememberSaveable { mutableStateOf(EmberPage.HOME) }
	val page = emberShownPage(selectedPage, entries)

	// A page of one library loads it when it shows; content that loaded recently isn't loaded again
	val library = remember(state.libraries, page) { emberPageLibrary(state.libraries, page) }
	LaunchedEffect(library) { library?.let(actions::loadLibrary) }

	val shelves = remember(state, page) { state.emberShelves(page) }
	val status = remember(state, page, shelves) { state.emberPageStatus(page, shelves) }
	val badges = remember(state) { state.emberBadgeSource() }
	val focus = rememberSaveable(saver = EmberFocus.saver) { EmberFocus() }
	val shelvesState = key(page) { rememberEmberShelvesState() }

	// The first focus goes back to the menu item that opened another screen (search, the Live TV guide), or else to
	// the current title once the page has something to focus. Not when the user moved focus already: focus the
	// system put on the menu by itself doesn't count.
	val returnTo = focus.returnTo?.takeIf { it in emberMenuItems(entries) }
	InitialFocus(
		requester = returnTo?.let { focus.menu(it) } ?: focus.content,
		ready = !focus.userMoved && (returnTo != null || status != EmberPageStatus.LOADING),
	)
	KeepContentFocus(shelves, status, page, focus)
	KeepFirstTitle(shelves, shelvesState, focus)
	EmberBackHandler(page, shelves, shelvesState, focus, onHomePage = { selectedPage = EmberPage.HOME })

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(EmberColors.Background)
			.onPreviewKeyEvent { event ->
				if (event.type == KeyEventType.KeyDown && !focus.keyPressed) focus.keyPressed = true
				false
			},
	) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.padding(top = EmberDimens.ContentTop)
				.onFocusChanged {
					focus.contentFocused = it.hasFocus
					if (it.hasFocus) {
						focus.area = EmberFocusArea.CONTENT
						focus.picked = null
					}
				}
				.focusGroup(),
		) {
			when (status) {
				EmberPageStatus.READY -> key(page) {
					EmberShelves(
						shelves = shelves,
						state = shelvesState,
						links = EmberShelfLinks(menu = focus.menu(page), content = focus.content),
						actions = actions,
						badges = badges,
					)
				}

				EmberPageStatus.LOADING -> EmberSkeleton()
				EmberPageStatus.FAILED -> EmberMessage(stringResource(R.string.home_looks_error), actions::retry, focus.content)
				EmberPageStatus.EMPTY -> EmberMessage(stringResource(R.string.home_looks_empty), actions::retry, focus.content)
			}
		}

		EmberMenu(
			state = state,
			page = page,
			focus = focus,
			actions = actions,
			onSelectPage = { selectedPage = it },
		)
	}
}

/**
 * Keeps focus when the content changes under it: a reload that takes away the focused title or its row (after
 * watching it to the end), or Try again that swaps the message for grey rows while the page loads. Focus would
 * be left nowhere, or jump to the top left corner. It goes to the title that takes the place instead, or to the
 * menu while there is nothing to focus.
 */
@Composable
private fun KeepContentFocus(
	shelves: List<EmberShelf>,
	status: EmberPageStatus,
	page: EmberPage,
	focus: EmberFocus,
) {
	val lifecycle = LocalLifecycleOwner.current.lifecycle
	// Read while composing the change, before it is applied
	val hadFocus = focus.contentFocused || focus.contentChecks > 0

	LaunchedEffect(shelves, status) {
		if (!hadFocus) return@LaunchedEffect
		focus.contentChecks++
		try {
			withFrameNanos { }
			// Not while the screen goes away, for example to open a title
			val lost = !focus.contentFocused && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
			if (lost) {
				val placed = status != EmberPageStatus.LOADING && focus.content.awaitRequestFocus()
				if (!placed) focus.menu(page).tryRequestFocus()
			}
		} finally {
			focus.contentChecks--
		}
	}
}

/**
 * Keeps focus on the first title of the page while its rows load, until the user presses a key. The rows show up
 * one by one as they load, and the first title gets focus as soon as there is one. A row that loads later can
 * come before it, for example Next up after the Top 10: it would stay hidden above the focused row, and the page
 * would seem to start with the Top 10. Before the rows have focus, the page just stays at its top, where the first
 * focus goes.
 *
 * Not on a page that had focus in its rows before (after coming back to the screen): focus goes back to the title
 * that had it.
 */
@Composable
private fun KeepFirstTitle(
	shelves: List<EmberShelf>,
	shelvesState: EmberShelvesState,
	focus: EmberFocus,
) {
	val fresh = remember(shelvesState) { shelvesState.activeKey == null }
	val first = shelves.firstOrNull()?.key

	LaunchedEffect(first) {
		if (first == null || !fresh || focus.keyPressed) return@LaunchedEffect
		when {
			!focus.contentFocused -> shelvesState.list.scrollToItem(0)
			shelvesState.activeKey != first -> shelvesState.goToTop(shelves)
		}
	}
}

/**
 * Back goes to the top of the page, then to the menu, then from another page to the home page, and then on to
 * the exit dialog of the app.
 */
@Composable
private fun EmberBackHandler(
	page: EmberPage,
	shelves: List<EmberShelf>,
	shelvesState: EmberShelvesState,
	focus: EmberFocus,
	onHomePage: () -> Unit,
) {
	val scope = rememberCoroutineScope()
	val action = emberBackAction(focus.area, shelvesState.isAtTop(shelves), page)

	LookBackHandler(enabled = action != EmberBackAction.EXIT) {
		when (action) {
			EmberBackAction.TO_TOP -> scope.launch {
				if (!shelvesState.goToTop(shelves)) focus.menu(page).tryRequestFocus()
			}

			EmberBackAction.TO_MENU -> focus.menu(page).tryRequestFocus()
			EmberBackAction.TO_HOME_PAGE -> {
				onHomePage()
				focus.menu(EmberPage.HOME).tryRequestFocus()
			}

			EmberBackAction.EXIT -> Unit
		}
	}
}

/**
 * A message instead of the rows, with a button to load again.
 */
@Composable
private fun EmberMessage(
	message: String,
	onRetry: () -> Unit,
	requester: FocusRequester,
) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(MessageSpacing, Alignment.CenterVertically),
		modifier = Modifier.fillMaxSize(),
	) {
		Text(
			text = message,
			style = EmberText.Message,
		)

		EmberPill(
			text = stringResource(R.string.home_looks_retry),
			selected = true,
			onClick = onRetry,
			modifier = Modifier.focusRequester(requester),
		)
	}
}

private val MessageSpacing = 16.dp

/**
 * Grey rows in place of the first rows while they load.
 */
@Composable
private fun EmberSkeleton(modifier: Modifier = Modifier) {
	Column(
		modifier = modifier
			.fillMaxSize()
			.padding(top = EmberDimens.RowTitleTop),
	) {
		repeat(SKELETON_ROWS) { row ->
			Column(modifier = Modifier.height(EmberDimens.RowHeight)) {
				Box(
					modifier = Modifier
						.padding(start = EmberDimens.Margin)
						.size(SkeletonTitleWidth, SkeletonTitleHeight)
						.background(EmberColors.Placeholder, SkeletonTitleShape),
				)

				Row(
					horizontalArrangement = Arrangement.spacedBy(EmberDimens.TileGap),
					modifier = Modifier
						.padding(top = EmberDimens.RowTitleHeight - SkeletonTitleHeight)
						.wrapContentWidth(Alignment.Start, unbounded = true)
						.padding(start = EmberDimens.Margin),
				) {
					repeat(SKELETON_TILES) { tile ->
						val width = if (row == 0 && tile == 0) EmberDimens.ExpandedWidth else EmberDimens.PosterWidth
						Box(
							modifier = Modifier
								.size(width, EmberDimens.TileHeight)
								.background(EmberColors.Placeholder, EmberTileShape),
						)
					}
				}
			}
		}
	}
}

private const val SKELETON_ROWS = 2
private const val SKELETON_TILES = 7
private val SkeletonTitleWidth = 160.dp
private val SkeletonTitleHeight = 16.dp
private val SkeletonTitleShape = RoundedCornerShape(4.dp)
