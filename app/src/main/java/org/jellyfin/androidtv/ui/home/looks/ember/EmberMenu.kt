package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookAvatar
import org.jellyfin.androidtv.ui.home.looks.shared.LookClock
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.home.looks.shared.LookWordmark
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus

/**
 * The menu at the top, always visible: the wordmark and the avatar at the left (the avatar opens the user
 * switcher), the search icon and the pages in the middle, and settings and the clock at the right.
 */
@Composable
internal fun EmberMenu(
	state: HomeLooksState,
	page: EmberPage,
	focus: EmberFocus,
	actions: HomeLookActions,
	onSelectPage: (EmberPage) -> Unit,
) {
	val entries = remember(state.libraries) { emberMenuEntries(state.libraries) }
	val scope = rememberCoroutineScope()
	val focusManager = LocalFocusManager.current

	Box(
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = EmberDimens.MenuTop)
			.height(EmberDimens.MenuHeight)
			.onFocusChanged { if (it.hasFocus) focus.area = EmberFocusArea.MENU }
			// Down goes to the current title of the focused row, not to whichever tile is under the menu item. Focus
			// moves on the next frame: a page picked with OK right before swaps in its rows then, and focus would be
			// lost on the old ones. When that title can't take focus, Down moves on as usual.
			.onPreviewKeyEvent { event ->
				val down = event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown
				if (down) {
					scope.launch {
						withFrameNanos { }
						if (!focus.content.awaitRequestFocus()) focusManager.moveFocus(FocusDirection.Down)
					}
				}
				down
			}
			.focusGroup(),
	) {
		Row(
			horizontalArrangement = Arrangement.spacedBy(WordmarkGap),
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.align(Alignment.CenterStart)
				.padding(start = EmberDimens.Margin),
		) {
			LookWordmark(wordmark = R.drawable.ember_wordmark, height = WordmarkHeight)

			// Each item is picked in the focus state when it's clicked, so focus comes back to it after the screen it
			// opens
			EmberAvatar(
				user = state.user,
				onClick = { focus.pick(EmberMenuItem.AVATAR, actions::switchUser) },
				modifier = Modifier.focusRequester(focus.menu(EmberMenuItem.AVATAR)),
			)
		}

		EmberMenuMiddle(
			entries = entries,
			page = page,
			focus = focus,
			actions = actions,
			onSelectPage = onSelectPage,
		)

		Row(
			horizontalArrangement = Arrangement.spacedBy(ClockGap),
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.align(Alignment.CenterEnd)
				.padding(end = EmberDimens.Margin),
		) {
			EmberMenuIcon(
				icon = R.drawable.ember_ic_settings,
				description = stringResource(R.string.lbl_settings),
				onClick = { focus.pick(EmberMenuItem.SETTINGS, actions::openSettings) },
				modifier = Modifier.focusRequester(focus.menu(EmberMenuItem.SETTINGS)),
			)
			if (state.showClock) LookClock(style = EmberText.Clock)
		}
	}
}

/**
 * The middle of the menu: the search icon, then the pages and Live TV.
 */
@Composable
private fun BoxScope.EmberMenuMiddle(
	entries: List<EmberMenuEntry>,
	page: EmberPage,
	focus: EmberFocus,
	actions: HomeLookActions,
	onSelectPage: (EmberPage) -> Unit,
) {
	Row(
		horizontalArrangement = Arrangement.spacedBy(EmberDimens.MenuSpacing),
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier.align(Alignment.Center),
	) {
		EmberMenuIcon(
			icon = R.drawable.ember_ic_search,
			description = stringResource(R.string.lbl_search),
			onClick = { focus.pick(EmberMenuItem.SEARCH, actions::openSearch) },
			modifier = Modifier.focusRequester(focus.menu(EmberMenuItem.SEARCH)),
		)

		// Keyed, so an item keeps focus when the items before it change (the libraries finished loading)
		entries.forEach { entry ->
			key(entry) {
				val target = entry.page
				EmberPill(
					text = stringResource(entry.label),
					selected = target == page,
					onClick = {
						focus.pick(entry.item) { if (target == null) actions.openLiveTv() else onSelectPage(target) }
					},
					modifier = Modifier.focusRequester(focus.menu(entry.item)),
				)
			}
		}
	}
}

private val ClockGap = 16.dp
private val WordmarkHeight = 22.dp
private val WordmarkGap = 24.dp

private val EmberMenuEntry.label: Int
	get() = when (this) {
		EmberMenuEntry.HOME -> R.string.lbl_home
		EmberMenuEntry.SHOWS -> R.string.ember_menu_shows
		EmberMenuEntry.MOVIES -> R.string.lbl_movies
		EmberMenuEntry.LIVE_TV -> R.string.lbl_live_tv
		EmberMenuEntry.MY -> R.string.ember_menu_my
	}

/**
 * How a pill shows its text: the [text] style, the [idle] text colour while the pill is neither focused nor
 * selected, where the text sits and the [padding] at its sides.
 */
@Immutable
internal data class EmberPillStyle(
	val text: TextStyle,
	val idle: Color,
	val alignment: Alignment,
	val padding: Dp,
) {
	companion object {
		/**
		 * The menu: grey text in the middle of the pill.
		 */
		val Menu = EmberPillStyle(EmberText.Menu, EmberColors.TextSecondary, Alignment.Center, EmberDimens.MenuPillPadding)
	}
}

/**
 * A text item of the menu, or a button. The selected page sits on a grey pill; the focused item is a white pill
 * with black text.
 */
@Composable
internal fun EmberPill(
	text: String,
	selected: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	style: EmberPillStyle = EmberPillStyle.Menu,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = when {
			focused -> EmberColors.TextPrimary
			selected -> EmberColors.MenuPill
			else -> Color.Transparent
		},
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "pill",
	)
	val content by animateColorAsState(
		targetValue = when {
			focused -> EmberColors.Background
			selected -> EmberColors.TextPrimary
			else -> style.idle
		},
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "pill text",
	)

	Box(
		contentAlignment = style.alignment,
		modifier = modifier
			.height(EmberDimens.MenuPillHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, CircleShape)
			.padding(horizontal = style.padding),
	) {
		Text(
			text = text,
			style = style.text,
			color = content,
			maxLines = 1,
		)
	}
}

/**
 * An icon of the menu (search, settings): a white circle with a black icon when focused.
 */
@Composable
private fun EmberMenuIcon(
	@DrawableRes icon: Int,
	description: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.size(EmberDimens.MenuPillHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(if (focused) EmberColors.TextPrimary else Color.Transparent, CircleShape),
	) {
		Image(
			painter = painterResource(icon),
			contentDescription = description,
			colorFilter = ColorFilter.tint(if (focused) EmberColors.Background else EmberColors.TextSecondary),
			modifier = Modifier.size(EmberDimens.MenuIconSize),
		)
	}
}

/**
 * The user's avatar (see [LookAvatar]) on a red rounded square, with a small caret. It opens the user switcher.
 */
@Composable
private fun EmberAvatar(
	user: LookUser?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }

	Row(
		horizontalArrangement = Arrangement.spacedBy(CaretGap),
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick),
	) {
		LookAvatar(
			user = user,
			size = EmberDimens.AvatarSize,
			modifier = Modifier
				.size(EmberDimens.AvatarSize)
				.drawWithContent {
					drawContent()
					drawEmberOutline(if (focused) 1f else 0f, EmberDimens.AvatarRadius)
				}
				.clip(RoundedCornerShape(EmberDimens.AvatarRadius))
				.background(EmberColors.Accent),
		)

		Image(
			painter = painterResource(R.drawable.ember_ic_caret),
			contentDescription = null,
			colorFilter = ColorFilter.tint(if (focused) EmberColors.TextPrimary else EmberColors.TextSecondary),
			modifier = Modifier.size(CaretSize),
		)
	}
}

private val CaretGap = 6.dp
private val CaretSize = 8.dp
