package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Tab
import androidx.tv.material3.TabDefaults
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus

private val TabLabelMaxWidth = 160.dp

/**
 * The tabs at the top: "For you" and the libraries ([tabs] holds null for "For you"), in a dark see-through pill
 * that keeps their names readable over any backdrop. The selected tab is a white pill. Focusing a tab selects it.
 * Left from the first tab opens the rail.
 *
 * @param focusBelow where Down goes from the tabs
 */
@Composable
internal fun LuminaTabs(
	tabs: List<LookLibrary?>,
	selected: Int,
	focusBelow: FocusRequester,
	onSelect: (Int) -> Unit,
	focus: LuminaFocus,
	modifier: Modifier = Modifier,
) {
	val focusManager = LocalFocusManager.current

	Box(
		modifier = modifier
			.onFocusChanged { if (it.hasFocus) focus.area = LuminaArea.TABS }
			.background(LuminaColors.TabContainer, CircleShape)
			.padding(4.dp),
	) {
		TabRow(
			selectedTabIndex = selected,
			containerColor = Color.Transparent,
			separator = { Spacer(modifier = Modifier.width(4.dp)) },
			indicator = { positions, _ -> positions.getOrNull(selected)?.let { LuminaTabPill(it) } },
			// Focus that comes to the tabs from below or from the rail lands on the selected tab
			modifier = Modifier
				.focusProperties { onEnter = { focus.selectedTab.tryRequestFocus() } }
				.focusGroup(),
		) {
			tabs.forEachIndexed { index, library ->
				Tab(
					selected = index == selected,
					onFocus = { onSelect(index) },
					onClick = { focusManager.moveFocus(FocusDirection.Down) },
					modifier = Modifier
						.then(if (index == selected) Modifier.focusRequester(focus.selectedTab) else Modifier)
						.focusProperties {
							down = focusBelow
							// Left from the first tab opens the rail, and Right from the last one stays there.
							// Otherwise focus would jump down into the first row, the nearest thing that way.
							if (index == 0) left = focus.railHome
							if (index == tabs.lastIndex) right = FocusRequester.Cancel
						},
					colors = TabDefaults.pillIndicatorTabColors(
						contentColor = LuminaColors.TextPrimary,
						inactiveContentColor = LuminaColors.TextSecondary,
						selectedContentColor = LuminaColors.Background,
						focusedContentColor = LuminaColors.Background,
						focusedSelectedContentColor = LuminaColors.Background,
					),
				) {
					// A long library name is shortened, so the tabs always fit on the screen
					Text(
						text = library?.name ?: stringResource(R.string.lumina_for_you),
						style = LuminaText.Tab,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier
							.padding(horizontal = 18.dp, vertical = 6.dp)
							.widthIn(max = TabLabelMaxWidth),
					)
				}
			}
		}
	}
}

/**
 * The white pill behind the selected tab. It slides to a newly selected tab.
 */
@Composable
private fun LuminaTabPill(position: DpRect) {
	val left by animateDpAsState(targetValue = position.left, label = "LuminaTabPill.left")
	val width by animateDpAsState(targetValue = position.right - position.left, label = "LuminaTabPill.width")

	Box(
		modifier = Modifier
			.fillMaxSize()
			.wrapContentSize(Alignment.TopStart)
			.offset { IntOffset(left.roundToPx(), position.top.roundToPx()) }
			.size(width = width, height = position.bottom - position.top)
			.background(LuminaColors.TextPrimary, CircleShape)
			// Behind the tab texts
			.zIndex(-1f),
	)
}
