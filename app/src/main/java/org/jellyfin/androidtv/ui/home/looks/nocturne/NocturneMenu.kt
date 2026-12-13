package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import org.jellyfin.androidtv.util.locale

private val MenuItemShape = RoundedCornerShape(3.dp)

/**
 * The menu of the Nocturne look. Closed it is a slim rail over the page: the avatar, and the icons of the pages
 * a little lower. When focus moves onto it, it opens into a panel with labels: the icons move up into place, and
 * My stuff and Settings show. Home is the selected item, as the menu only shows on the home page. The panel
 * itself is drawn by the scrim of the drawer (see [NocturneHome]).
 *
 * Focus that comes to the menu lands on Home, and Right goes back to where it was on the page.
 *
 * @param home put on the Home item.
 * @param page the page next to the menu. Focus that comes to it goes back to where it was.
 */
@Composable
internal fun NocturneMenu(
	open: Boolean,
	user: LookUser?,
	libraries: NocturneLibraries,
	hasLiveTv: Boolean,
	home: FocusRequester,
	page: FocusRequester,
	actions: HomeLookActions,
	modifier: Modifier = Modifier,
) {
	val drop by animateDpAsState(
		targetValue = if (open) 0.dp else NocturneSizes.RailDrop,
		label = "NocturneMenuDrop",
	)
	// My stuff and Settings only show in the open menu
	val extras by animateFloatAsState(targetValue = if (open) 1f else 0f, label = "NocturneMenuExtras")
	val extrasModifier = Modifier.graphicsLayer { alpha = extras }

	Column(
		modifier = modifier
			.focusProperties { onEnter = { home.tryRequestFocus() } }
			.onPreviewKeyEvent { event ->
				event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight && page.tryRequestFocus()
			}
			.focusGroup()
			.width(if (open) NocturneSizes.MenuWidth else NocturneSizes.RailWidth)
			.fillMaxHeight()
			.padding(start = 12.dp, end = 4.dp, top = 21.dp, bottom = 24.dp),
	) {
		NocturneMenuItem(
			label = user?.name ?: stringResource(R.string.lbl_switch_user),
			open = open,
			onClick = actions::switchUser,
		) {
			NocturneAvatar(user)
		}
		NocturneMenuItem(
			label = stringResource(R.string.nocturne_my_stuff),
			icon = R.drawable.nocturne_ic_my_stuff,
			open = open,
			onClick = actions::openFavorites,
			modifier = extrasModifier,
		)

		Spacer(modifier = Modifier.height(30.dp))

		// The libraries scroll when a server has more of them than fit
		Column(
			modifier = Modifier
				.weight(1f)
				.offset { IntOffset(0, drop.roundToPx()) }
				.verticalScroll(rememberScrollState()),
		) {
			NocturneMenuItem(
				label = stringResource(R.string.lbl_search),
				icon = R.drawable.nocturne_ic_search,
				open = open,
				onClick = actions::openSearch,
			)
			NocturneMenuItem(
				label = stringResource(R.string.lbl_home),
				icon = R.drawable.nocturne_ic_home,
				open = open,
				selected = true,
				// The home page is already showing
				onClick = {},
				modifier = Modifier.focusRequester(home),
			)
			libraries.series?.let { library ->
				NocturneMenuItem(
					label = stringResource(R.string.lbl_series),
					icon = R.drawable.nocturne_ic_series,
					open = open,
					onClick = { actions.openLibrary(library) },
				)
			}
			libraries.movies?.let { library ->
				NocturneMenuItem(
					label = stringResource(R.string.lbl_movies),
					icon = R.drawable.nocturne_ic_movies,
					open = open,
					onClick = { actions.openLibrary(library) },
				)
			}
			libraries.others.forEach { library ->
				key(library.id) {
					NocturneMenuItem(
						label = library.name,
						icon = R.drawable.nocturne_ic_library,
						open = open,
						onClick = { actions.openLibrary(library) },
					)
				}
			}
			if (hasLiveTv) {
				NocturneMenuItem(
					label = stringResource(R.string.lbl_live_tv),
					icon = R.drawable.nocturne_ic_live_tv,
					open = open,
					onClick = actions::openLiveTv,
				)
			}
		}

		NocturneMenuItem(
			label = stringResource(R.string.lbl_settings),
			icon = R.drawable.nocturne_ic_settings,
			open = open,
			onClick = actions::openSettings,
			modifier = extrasModifier,
		)
	}
}

/**
 * A menu item with an icon from the resources.
 */
@Composable
private fun NocturneMenuItem(
	label: String,
	@DrawableRes icon: Int,
	open: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	selected: Boolean = false,
) = NocturneMenuItem(
	label = label,
	open = open,
	onClick = onClick,
	modifier = modifier,
	selected = selected,
) { highlighted ->
	Icon(
		painter = painterResource(icon),
		// The label says it when the menu is open
		contentDescription = if (open) null else label,
		tint = if (highlighted) NocturneColors.TextPrimary else NocturneColors.RailIcon,
		modifier = Modifier.size(NocturneSizes.MenuIcon),
	)
}

/**
 * A menu item: the icon in the rail, and when the menu is open the label next to it. The focused item is white,
 * the others dim; the selected item is white too, with a purple bar before its label.
 */
@Composable
private fun NocturneMenuItem(
	label: String,
	open: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	selected: Boolean = false,
	icon: @Composable (highlighted: Boolean) -> Unit,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	val highlighted = focused || selected

	Surface(
		onClick = onClick,
		modifier = modifier
			.fillMaxWidth()
			.height(NocturneSizes.MenuItemHeight),
		shape = ClickableSurfaceDefaults.shape(MenuItemShape),
		colors = ClickableSurfaceDefaults.colors(
			containerColor = Color.Transparent,
			contentColor = NocturneColors.RailIcon,
			focusedContainerColor = Color.Transparent,
			focusedContentColor = NocturneColors.TextPrimary,
		),
		scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
		interactionSource = interactionSource,
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.fillMaxSize(),
		) {
			Box(
				contentAlignment = Alignment.Center,
				modifier = Modifier.width(NocturneSizes.MenuIconSlot),
			) {
				icon(highlighted)
			}

			if (open) {
				Box(
					modifier = Modifier
						.size(width = 3.dp, height = 16.dp)
						.background(if (selected) NocturneColors.Accent else Color.Transparent),
				)
				Spacer(modifier = Modifier.width(9.dp))
				Text(
					text = label,
					style = NocturneText.Menu,
					color = if (highlighted) NocturneColors.TextPrimary else NocturneColors.RailIcon,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}
	}
}

/**
 * The user as a purple circle with their initial.
 */
@Composable
private fun NocturneAvatar(user: LookUser?) {
	val locale = LocalContext.current.locale

	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(NocturneSizes.Avatar)
			.background(NocturneColors.AccentDeep, CircleShape),
	) {
		Text(
			text = user?.name?.take(1)?.uppercase(locale).orEmpty(),
			style = NocturneText.Avatar,
		)
	}
}
