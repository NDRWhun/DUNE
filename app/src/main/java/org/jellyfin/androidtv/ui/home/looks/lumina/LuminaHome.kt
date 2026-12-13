package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookBackHandler
import org.jellyfin.androidtv.ui.home.looks.shared.LookClock
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
import org.jellyfin.androidtv.ui.home.looks.shared.lookRowTitle
import org.jellyfin.androidtv.ui.home.looks.shared.standardRows

// A plain first version of the Lumina look: rows of wide cards. The full look replaces this file.

private val Background = Color(0xFF0B0E1A)
private val Placeholder = Color(0xFF151B2E)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFFCAD2E6)
private val TileSize = DpSize(220.dp, 124.dp)

/**
 * The Lumina home look.
 */
@Composable
fun LuminaHome(
	state: HomeLooksState,
	actions: HomeLookActions,
	modifier: Modifier = Modifier,
) {
	val rows = remember(state) { state.standardRows() }

	Column(
		modifier = modifier
			.fillMaxSize()
			.background(Background),
	) {
		LuminaMenu(state, actions)

		Box(modifier = Modifier.weight(1f)) {
			when {
				rows.isNotEmpty() -> LuminaRows(rows, actions)
				state.failed -> LuminaMessage(stringResource(R.string.home_looks_error), onRetry = actions::retry)
				!state.loading -> LuminaMessage(stringResource(R.string.home_looks_empty), onRetry = actions::retry)
			}
		}
	}
}

/**
 * A plain menu, so search, settings and the other screens stay reachable until the full look adds its own.
 */
@Composable
private fun LuminaMenu(
	state: HomeLooksState,
	actions: HomeLookActions,
) {
	Row(
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.padding(start = 76.dp, end = 48.dp, top = 20.dp)
			.focusRestorer()
			.focusGroup(),
	) {
		LuminaTextButton(stringResource(R.string.lbl_search), actions::openSearch)
		LuminaTextButton(stringResource(R.string.lbl_favorites), actions::openFavorites)
		if (state.hasLiveTv) LuminaTextButton(stringResource(R.string.lbl_live_tv), actions::openLiveTv)
		LuminaTextButton(stringResource(R.string.lbl_settings), actions::openSettings)
		LuminaTextButton(stringResource(R.string.lbl_switch_user), actions::switchUser)

		Spacer(modifier = Modifier.weight(1f))

		if (state.showClock) {
			LookClock(style = TextStyle(fontFamily = LookFonts.NunitoSans, fontSize = 16.sp, color = TextSecondary))
		}
	}
}

/**
 * A text button in the colors of the look, for the menu and the error message.
 */
@Composable
private fun LuminaTextButton(
	text: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Button(
		onClick = onClick,
		modifier = modifier,
		scale = ButtonDefaults.scale(focusedScale = 1f),
		colors = ButtonDefaults.colors(
			containerColor = Color.Transparent,
			contentColor = TextSecondary,
			focusedContainerColor = TextPrimary,
			focusedContentColor = Background,
		),
		contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
	) {
		Text(text = text, style = TextStyle(fontFamily = LookFonts.NunitoSans, fontWeight = FontWeight.Medium, fontSize = 14.sp))
	}
}

@Composable
private fun LuminaRows(
	rows: List<LookRow>,
	actions: HomeLookActions,
) {
	val list = remember { FocusRequester() }
	val firstRow = remember { FocusRequester() }
	val listState = rememberLazyListState()
	val scope = rememberCoroutineScope()
	val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

	InitialFocus(list)
	// Back scrolls up to the first row, a second Back goes on to the exit dialog
	LookBackHandler(enabled = scrolled) {
		scope.launch {
			listState.scrollToItem(0)
			firstRow.awaitRequestFocus()
		}
	}

	LazyColumn(
		state = listState,
		contentPadding = PaddingValues(top = 24.dp, bottom = 48.dp),
		verticalArrangement = Arrangement.spacedBy(28.dp),
		modifier = Modifier
			.fillMaxSize()
			.focusRequester(list)
			.focusRestorer()
			.focusGroup(),
	) {
		itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
			Column(modifier = Modifier.fillMaxWidth()) {
				Text(
					text = lookRowTitle(row),
					style = TextStyle(fontFamily = LookFonts.NunitoSans, fontWeight = FontWeight.Bold, fontSize = 15.sp),
					color = TextPrimary,
					modifier = Modifier.padding(start = 88.dp, bottom = 12.dp),
				)

				LazyRow(
					contentPadding = PaddingValues(horizontal = 88.dp),
					horizontalArrangement = Arrangement.spacedBy(12.dp),
					modifier = Modifier
						.then(if (index == 0) Modifier.focusRequester(firstRow) else Modifier)
						.focusRestorer()
						.focusGroup(),
				) {
					items(row.items, key = { it.id.toString() }) { item ->
						Card(
							onClick = { actions.openItem(item) },
							modifier = Modifier.size(TileSize),
							shape = CardDefaults.shape(RoundedCornerShape(6.dp)),
							colors = CardDefaults.colors(containerColor = Placeholder),
							scale = CardDefaults.scale(focusedScale = 1.08f),
							border = CardDefaults.border(
								focusedBorder = Border(
									border = BorderStroke(3.dp, TextPrimary),
									shape = RoundedCornerShape(6.dp),
								),
							),
						) {
							LookImage(
								image = item.images.landscape,
								size = TileSize,
								contentDescription = item.title,
								modifier = Modifier.fillMaxSize(),
							)
						}
					}
				}
			}
		}
	}
}

@Composable
private fun LuminaMessage(
	message: String,
	onRetry: () -> Unit,
) {
	val button = remember { FocusRequester() }
	InitialFocus(button)

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
		modifier = Modifier.fillMaxSize(),
	) {
		Text(
			text = message,
			style = TextStyle(fontFamily = LookFonts.NunitoSans, fontSize = 16.sp),
			color = TextSecondary,
		)
		LuminaTextButton(
			text = stringResource(R.string.home_looks_retry),
			onClick = onRetry,
			modifier = Modifier.focusRequester(button),
		)
	}
}
