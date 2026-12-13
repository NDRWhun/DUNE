package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
	val focus = remember { EmberFocus() }
	val shelvesState = key(page) { rememberEmberShelvesState() }

	// The first title gets focus once the page has something to focus, unless the user already moved
	InitialFocus(focus.content, ready = status != EmberPageStatus.LOADING && focus.area == EmberFocusArea.NONE)
	// A page picked in the menu keeps focus on its menu item while its rows replace the old ones
	LaunchedEffect(page) {
		if (focus.area == EmberFocusArea.MENU) focus.menu(page).awaitRequestFocus()
	}
	EmberBackHandler(page, shelves, shelvesState, focus, onHomePage = { selectedPage = EmberPage.HOME })

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(EmberColors.Background),
	) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.padding(top = EmberDimens.ContentTop)
				.onFocusChanged { if (it.hasFocus) focus.area = EmberFocusArea.CONTENT }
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
