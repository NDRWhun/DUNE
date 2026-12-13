package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.focus.FocusRequester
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
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookClock
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus

/**
 * Focus targets the menu and the rows hand focus to, and where focus is.
 */
@Stable
internal class EmberFocus {
	/**
	 * The current title of the focused row, or the button of a message.
	 */
	val content = FocusRequester()

	private val pages = EmberPage.entries.associateWith { FocusRequester() }

	var area by mutableStateOf(EmberFocusArea.NONE)

	/**
	 * Whether the content has focus right now. It isn't state: it is read while the content changes, to know
	 * whether the content had focus before that change.
	 */
	var contentFocused = false

	/**
	 * How many changes of the content are being checked for lost focus. A change that comes while one is checked
	 * is checked as well.
	 */
	var contentChecks = 0

	/**
	 * The menu item of a page.
	 */
	fun menu(page: EmberPage): FocusRequester = pages.getValue(page)
}

/**
 * The menu at the top, always visible: the avatar at the left (it opens the user switcher), the search icon and
 * the pages in the middle, and settings and the clock at the right.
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
		EmberAvatar(
			user = state.user,
			onClick = actions::switchUser,
			modifier = Modifier
				.align(Alignment.CenterStart)
				.padding(start = EmberDimens.Margin),
		)

		Row(
			horizontalArrangement = Arrangement.spacedBy(EmberDimens.MenuSpacing),
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.align(Alignment.Center),
		) {
			EmberMenuIcon(R.drawable.ember_ic_search, stringResource(R.string.lbl_search), actions::openSearch)

			// Keyed, so an item keeps focus when the items before it change (the libraries finished loading)
			entries.forEach { entry ->
				key(entry) {
					val target = entry.page
					EmberPill(
						text = stringResource(entry.label),
						selected = target == page,
						onClick = { if (target == null) actions.openLiveTv() else onSelectPage(target) },
						modifier = if (target == null) Modifier else Modifier.focusRequester(focus.menu(target)),
					)
				}
			}
		}

		Row(
			horizontalArrangement = Arrangement.spacedBy(ClockGap),
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.align(Alignment.CenterEnd)
				.padding(end = EmberDimens.Margin),
		) {
			EmberMenuIcon(R.drawable.ic_settings, stringResource(R.string.lbl_settings), actions::openSettings)
			if (state.showClock) LookClock(style = EmberText.Clock)
		}
	}
}

private val ClockGap = 16.dp

private val EmberMenuEntry.label: Int
	get() = when (this) {
		EmberMenuEntry.HOME -> R.string.lbl_home
		EmberMenuEntry.SHOWS -> R.string.ember_menu_shows
		EmberMenuEntry.MOVIES -> R.string.lbl_movies
		EmberMenuEntry.LIVE_TV -> R.string.lbl_live_tv
		EmberMenuEntry.MY -> R.string.ember_menu_my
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
			else -> EmberColors.TextSecondary
		},
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "pill text",
	)

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.height(EmberDimens.MenuPillHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, CircleShape)
			.padding(horizontal = EmberDimens.MenuPillPadding),
	) {
		Text(
			text = text,
			style = EmberText.Menu,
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
) {
	var focused by remember { mutableStateOf(false) }

	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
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
 * The user's avatar, or their initial on a red square, with a small caret. It opens the user switcher.
 */
@Composable
private fun EmberAvatar(
	user: LookUser?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val avatar = user?.avatar
	var failed by remember(avatar) { mutableStateOf(false) }

	Row(
		horizontalArrangement = Arrangement.spacedBy(CaretGap),
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick),
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.size(EmberDimens.AvatarSize)
				.drawWithContent {
					drawContent()
					drawEmberOutline(if (focused) 1f else 0f, EmberDimens.AvatarRadius)
				}
				.clip(RoundedCornerShape(EmberDimens.AvatarRadius))
				.background(EmberColors.Accent),
		) {
			Text(
				text = user?.name?.firstOrNull()?.uppercase().orEmpty(),
				style = EmberText.Avatar,
			)

			if (avatar != null && !failed) {
				LookImage(
					image = avatar,
					size = DpSize(EmberDimens.AvatarSize, EmberDimens.AvatarSize),
					modifier = Modifier.fillMaxSize(),
					contentDescription = user?.name,
					onError = { failed = true },
				)
			}
		}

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
