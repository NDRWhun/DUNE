package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import org.jellyfin.sdk.model.api.CollectionType

private const val RAIL_SCRIM_MILLIS = 250

/**
 * The left rail: the user's avatar at the top, then Search, Home, Live, Movies, Series, Watchlist and Settings
 * in the middle. It is a slim column of icons until focus moves onto it, then it opens
 * with labels (see [LuminaRailScrim] for the scrim behind it). Focus that enters the rail lands on Home, and
 * Right goes back to where focus was on the page.
 *
 * @param onHome what Home does: back to the top of "For you"
 */
@Composable
internal fun LuminaRail(
	open: Boolean,
	state: HomeLooksState,
	actions: HomeLookActions,
	focus: LuminaFocus,
	onHome: () -> Unit,
) {
	val movies = remember(state.libraries) { state.libraries.firstOrNull { it.collectionType == CollectionType.MOVIES } }
	val series = remember(state.libraries) { state.libraries.firstOrNull { it.collectionType == CollectionType.TVSHOWS } }
	val toPage = Modifier.focusProperties { right = focus.page }

	Box(
		modifier = Modifier
			.fillMaxHeight()
			.width(if (open) LuminaSizes.RailOpen else LuminaSizes.Rail)
			.focusProperties { onEnter = { focus.railHome.tryRequestFocus() } }
			.focusGroup(),
	) {
		LuminaRailUser(
			user = state.user,
			open = open,
			onClick = actions::switchUser,
			modifier = toPage
				.align(Alignment.TopStart)
				.padding(top = 20.dp),
		)

		Column(
			verticalArrangement = Arrangement.spacedBy(8.dp),
			modifier = Modifier
				.align(Alignment.CenterStart)
				.fillMaxWidth(),
		) {
			LuminaRailItem(
				icon = R.drawable.lumina_ic_search,
				label = stringResource(R.string.lbl_search),
				open = open,
				onClick = actions::openSearch,
				modifier = toPage,
			)
			LuminaRailItem(
				icon = R.drawable.lumina_ic_home,
				label = stringResource(R.string.lbl_home),
				open = open,
				current = true,
				onClick = onHome,
				modifier = toPage.focusRequester(focus.railHome),
			)
			if (state.hasLiveTv) {
				LuminaRailItem(
					icon = R.drawable.lumina_ic_live,
					label = stringResource(R.string.lbl_live),
					open = open,
					onClick = actions::openLiveTv,
					modifier = toPage,
				)
			}
			if (movies != null) {
				LuminaRailItem(
					icon = R.drawable.lumina_ic_movies,
					label = stringResource(R.string.lbl_movies),
					open = open,
					onClick = { actions.openLibrary(movies) },
					modifier = toPage,
				)
			}
			if (series != null) {
				LuminaRailItem(
					icon = R.drawable.lumina_ic_series,
					label = stringResource(R.string.lbl_series),
					open = open,
					onClick = { actions.openLibrary(series) },
					modifier = toPage,
				)
			}
			LuminaRailItem(
				icon = R.drawable.lumina_ic_watchlist,
				label = stringResource(R.string.lumina_watchlist),
				open = open,
				onClick = actions::openFavorites,
				modifier = toPage,
			)
			LuminaRailItem(
				icon = R.drawable.lumina_ic_settings,
				label = stringResource(R.string.lbl_settings),
				open = open,
				onClick = actions::openSettings,
				modifier = toPage,
			)
		}
	}
}

@Composable
private fun railItemColors(current: Boolean) = ClickableSurfaceDefaults.colors(
	containerColor = Color.Transparent,
	contentColor = if (current) LuminaColors.TextPrimary else LuminaColors.RailIcon,
	focusedContainerColor = LuminaColors.TextPrimary,
	focusedContentColor = LuminaColors.Background,
	pressedContainerColor = LuminaColors.TextPrimary,
	pressedContentColor = LuminaColors.Background,
)

/**
 * An icon of the rail, with its label when the rail is open. Focus turns it into a white pill.
 *
 * @param current whether it is the screen that shows (Home), drawn in white
 */
@Composable
private fun LuminaRailItem(
	@DrawableRes icon: Int,
	label: String,
	open: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	current: Boolean = false,
) {
	Surface(
		onClick = onClick,
		modifier = modifier
			.padding(horizontal = 10.dp)
			.fillMaxWidth()
			.height(LuminaSizes.RailItem),
		shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
		colors = railItemColors(current),
		scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
	) {
		// No padding at the end: the closed rail only has room for the icon
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.fillMaxSize()
				.padding(start = 12.dp),
		) {
			Icon(
				painter = painterResource(icon),
				contentDescription = if (open) null else label,
				modifier = Modifier.size(LuminaSizes.RailIcon),
			)
			if (open) {
				Spacer(modifier = Modifier.width(16.dp))
				Text(
					text = label,
					style = LuminaText.Rail,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.padding(end = 16.dp),
				)
			}
		}
	}
}

/**
 * The avatar of the user at the top of the rail. Pressing it switches the user.
 */
@Composable
private fun LuminaRailUser(
	user: LookUser?,
	open: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Surface(
		onClick = onClick,
		modifier = modifier
			.padding(horizontal = 10.dp)
			.fillMaxWidth()
			.height(LuminaSizes.RailItem),
		shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
		colors = railItemColors(current = true),
		scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.fillMaxSize()
				.padding(start = 6.dp),
		) {
			LuminaAvatar(user = user, modifier = Modifier.size(LuminaSizes.Avatar))
			if (open && user != null) {
				Spacer(modifier = Modifier.width(12.dp))
				Text(
					text = user.name,
					style = LuminaText.Rail,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.padding(end = 16.dp),
				)
			}
		}
	}
}

@Composable
private fun LuminaAvatar(
	user: LookUser?,
	modifier: Modifier = Modifier,
) {
	val avatar = user?.avatar
	var failed by remember(avatar) { mutableStateOf(false) }

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.clip(CircleShape)
			.background(LuminaColors.Surface),
	) {
		if (avatar != null && !failed) {
			LookImage(
				image = avatar,
				size = DpSize(LuminaSizes.Avatar, LuminaSizes.Avatar),
				modifier = Modifier.fillMaxSize(),
				contentDescription = user?.name,
				onError = { failed = true },
			)
		} else {
			Text(text = user?.name?.take(1)?.uppercase().orEmpty(), style = LuminaText.Avatar)
		}
	}
}

/**
 * Darkens the page behind the open rail, fading in and out with it.
 */
@Composable
internal fun LuminaRailScrim(
	open: Boolean,
	modifier: Modifier = Modifier,
) {
	val alpha by animateFloatAsState(
		targetValue = if (open) 1f else 0f,
		animationSpec = tween(RAIL_SCRIM_MILLIS),
		label = "LuminaRailScrim",
	)

	Box(
		modifier = modifier
			.fillMaxSize()
			.drawBehind { if (alpha > 0f) drawRect(LuminaBrushes.RailScrim, alpha = alpha) },
	)
}
