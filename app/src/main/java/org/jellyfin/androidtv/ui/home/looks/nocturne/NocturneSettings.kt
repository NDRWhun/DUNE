package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.ember.EmberPivot
import org.jellyfin.androidtv.ui.home.looks.ember.EmberSettingsFocus
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable
import org.jellyfin.androidtv.ui.home.looks.shared.LookBackHandler
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.settings.SettingItem
import org.jellyfin.androidtv.ui.settings.SettingsActions
import org.jellyfin.androidtv.ui.settings.SettingsCategory
import org.jellyfin.androidtv.ui.settings.SettingsOverlay
import org.jellyfin.androidtv.ui.settings.SettingsPage
import org.jellyfin.androidtv.ui.settings.SettingsSection
import org.jellyfin.androidtv.ui.settings.SettingsUiState
import org.jellyfin.androidtv.ui.settings.interactive
import org.jellyfin.androidtv.ui.settings.settingsIcon
import org.jellyfin.androidtv.ui.settings.text

/**
 * Focus highlights of the settings fade in and out in 150 ms.
 */
internal const val NOCTURNE_SETTINGS_FOCUS_MILLIS = 150

/**
 * Items that can't be changed right now are dimmed.
 */
internal const val NOCTURNE_SETTINGS_DISABLED_ALPHA = 0.38f

/**
 * Sizes and places of the Nocturne settings, on the 960x540 dp screen of a TV.
 */
internal object NocturneSettingsDimens {
	/**
	 * Left edge of the title and of the category list, where the texts of the home page start.
	 */
	val SideStart = NocturneSizes.ContentStart
	val HeaderTop = 36.dp
	val HeaderHeight = 44.dp

	/**
	 * The category list: rows from x 76 to 308, on a 36 dp pitch from y 108.
	 */
	val CategoriesTop = 108.dp
	val CategoryWidth = 232.dp
	val CategoryHeight = 34.dp
	val CategoryGap = 2.dp
	val CategoryPadding = 10.dp
	val CategoryIcon = 20.dp
	val CategoryIconGap = 12.dp
	val MarkerWidth = 3.dp
	val MarkerHeight = 16.dp
	val MarkerGap = 9.dp

	/**
	 * The items: cards from x 348 to 896, the first one level with the first category.
	 */
	val DetailsStart = 348.dp
	val DetailsWidth = 548.dp
	val ContentTop = 28.dp
	val ListBottom = 40.dp
	val ItemGap = 6.dp
	val ItemPadding = 18.dp
	val ItemPaddingVertical = 10.dp
	val ItemMinHeight = 48.dp
	val SectionGap = 14.dp

	/**
	 * Where a list keeps its focused item, from the top of the list.
	 */
	val ListPivot = 96.dp

	/**
	 * The dark panels of a choice, a slider, a button to assign and a question.
	 */
	val PanelPadding = 20.dp
	val PanelGap = 14.dp

	val CategoryShape = RoundedCornerShape(6.dp)
	val ItemShape = RoundedCornerShape(8.dp)
	val PanelShape = RoundedCornerShape(12.dp)
	val ButtonShape = RoundedCornerShape(6.dp)
}

/**
 * The colours of the Nocturne settings, on top of [NocturneColors].
 */
internal object NocturneSettingsColors {
	/**
	 * The focused category, item, option or button: solid white with dark text.
	 */
	val Focus = Color.White
	val OnFocus = NocturneColors.Background
	val OnFocusValue = Color(0xFF3B3548)
	val OnFocusSummary = Color(0xFF5F5872)

	/**
	 * A card of an item, a little see-through so the background glows through.
	 */
	val Card = Color(0xB815121C)

	/**
	 * The panels of a choice, a slider, a button to assign and a question.
	 */
	val Panel = Color(0xF0161220)
	val PanelBorder = Color(0x338B5CF6)

	/**
	 * Dims the settings behind a question.
	 */
	val Scrim = Color(0xB3050507)

	/**
	 * The track of a switch that is off, on a card and on a focused (white) card.
	 */
	val SwitchOff = NocturneColors.Inactive
	val SwitchOffFocused = Color(0xFFB9B3C9)
}

/**
 * The text styles of the Nocturne settings, in Inter like the rest of the look.
 */
internal object NocturneSettingsText {
	val Title = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Bold,
		fontSize = 28.sp,
		color = NocturneColors.TextPrimary,
	)
	val PageTitle = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Bold,
		fontSize = 20.sp,
		color = NocturneColors.TextPrimary,
	)
	val Item = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp)
	val Value = TextStyle(fontFamily = LookFonts.Inter, fontSize = 13.sp, lineHeight = 18.sp)
	val Summary = TextStyle(fontFamily = LookFonts.Inter, fontSize = 12.sp, lineHeight = 16.sp)

	/**
	 * The title of a section, in small capitals with wide spacing.
	 */
	val Section = NocturneText.Label

	/**
	 * The question of a confirmation, the value of a slider and the button of a key capture.
	 */
	val Large = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Bold,
		fontSize = 26.sp,
		color = NocturneColors.TextPrimary,
	)
}

/**
 * The settings in the Nocturne look, over its own dark purple background: the title and the categories with their
 * icons on the left, the items of the shown category as cards on the right. Focus moves from a category to its
 * items with Right or OK, and back with Left or Back. A choice, a slider or a button to assign shows in a dark panel
 * in place of the items; a question shows in a panel over the dimmed screen.
 */
@Composable
internal fun NocturneSettings(
	state: SettingsUiState,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val focus = remember { EmberSettingsFocus() }
	val page = state.shownPage
	val overlayShown = state.overlay != null
	val category by rememberUpdatedState(state.category)

	LookBackHandler {
		// Back from the items of a category goes to the list first
		if (focus.inItems && state.overlay == null && state.subPage == null) focus.leaveItems() else actions.back()
	}

	// The category list takes focus at the start, and again when focus leaves the items. What shows over the items
	// takes focus itself.
	LaunchedEffect(focus.inItems, overlayShown) {
		if (!focus.inItems && !overlayShown) focus.focusCategory(category)
	}

	// Focus comes back to the items after another page opened or closed, or what showed over them closed
	LaunchedEffect(focus.inItems, page, overlayShown) {
		if (focus.inItems && !overlayShown) focus.focusItems(page)
	}

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(NocturneColors.Background)
			.paint(
				painter = painterResource(R.drawable.nocturne_settings_background),
				sizeToIntrinsics = false,
				contentScale = ContentScale.Crop,
			),
	) {
		val confirmation = (state.overlay as? SettingsOverlay.Confirm)?.confirmation
		if (confirmation != null) {
			NocturneSettingsConfirmation(confirmation, actions)
		} else {
			Box(
				contentAlignment = Alignment.CenterStart,
				modifier = Modifier
					.padding(start = NocturneSettingsDimens.SideStart, top = NocturneSettingsDimens.HeaderTop)
					.height(NocturneSettingsDimens.HeaderHeight),
			) {
				Text(text = stringResource(R.string.lbl_settings), style = NocturneSettingsText.Title, maxLines = 1)
			}

			NocturneSettingsCategories(state, actions, focus)
			NocturneSettingsDetails(state, actions, focus)
		}
	}
}

/**
 * The categories, each with its icon. The focused one shows its items; Right or OK moves focus to them. While focus
 * is on the items, a purple mark stays before the category they belong to.
 */
@Composable
private fun NocturneSettingsCategories(
	state: SettingsUiState,
	actions: SettingsActions,
	focus: EmberSettingsFocus,
) {
	Column(
		verticalArrangement = Arrangement.spacedBy(NocturneSettingsDimens.CategoryGap),
		modifier = Modifier
			.padding(start = NocturneSettingsDimens.SideStart, top = NocturneSettingsDimens.CategoriesTop)
			.onPreviewKeyEvent { event ->
				val right = event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight
				if (right) focus.enterItems()
				right
			}
			.focusGroup()
			.verticalScroll(rememberScrollState()),
	) {
		state.categories.forEachIndexed { index, category ->
			NocturneCategory(
				category = category,
				selected = category == state.category,
				onClick = focus::enterItems,
				modifier = Modifier
					.focusProperties {
						if (index == 0) up = FocusRequester.Cancel
						if (index == state.categories.lastIndex) down = FocusRequester.Cancel
					}
					.focusRequester(focus.categoryRequester(category))
					// Only a category chosen in the list shows its page. While the items have focus, a category can get it for
					// a moment, when the focused item is replaced by the options of a choice before they take focus.
					.onFocusChanged { if (it.isFocused && !focus.inItems) actions.showCategory(category) },
			)
		}
	}
}

/**
 * A category in the list: its icon and name, dim until it is shown, white on a white highlight while focused.
 */
@Composable
private fun NocturneCategory(
	category: SettingsCategory,
	selected: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) NocturneSettingsColors.Focus else Color.Transparent,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "category",
	)
	val content by animateColorAsState(
		targetValue = when {
			focused -> NocturneSettingsColors.OnFocus
			selected -> NocturneColors.TextPrimary
			else -> NocturneColors.TextSecondary
		},
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "category content",
	)

	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.width(NocturneSettingsDimens.CategoryWidth)
			.height(NocturneSettingsDimens.CategoryHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, NocturneSettingsDimens.CategoryShape)
			.padding(end = NocturneSettingsDimens.CategoryPadding),
	) {
		Box(
			modifier = Modifier
				.size(NocturneSettingsDimens.MarkerWidth, NocturneSettingsDimens.MarkerHeight)
				.background(if (selected && !focused) NocturneColors.Accent else Color.Transparent),
		)
		Spacer(modifier = Modifier.width(NocturneSettingsDimens.MarkerGap))
		Image(
			painter = painterResource(settingsIcon(HomeStyle.NOCTURNE, category)),
			contentDescription = null,
			colorFilter = ColorFilter.tint(content),
			modifier = Modifier.size(NocturneSettingsDimens.CategoryIcon),
		)
		Spacer(modifier = Modifier.width(NocturneSettingsDimens.CategoryIconGap))
		Text(
			text = stringResource(category.title),
			style = NocturneText.Menu,
			color = content,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
	}
}

/**
 * The right side: the title of the shown page, then its items, or what shows in their place.
 */
@Composable
private fun NocturneSettingsDetails(
	state: SettingsUiState,
	actions: SettingsActions,
	focus: EmberSettingsFocus,
) {
	Column(
		modifier = Modifier
			.padding(start = NocturneSettingsDimens.DetailsStart)
			.width(NocturneSettingsDimens.DetailsWidth)
			.fillMaxHeight(),
	) {
		Box(
			contentAlignment = Alignment.CenterStart,
			modifier = Modifier
				.padding(top = NocturneSettingsDimens.HeaderTop)
				.height(NocturneSettingsDimens.HeaderHeight),
		) {
			Text(
				text = state.shownPage.title.text(),
				style = NocturneSettingsText.PageTitle,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
		}

		// A panel is only as tall as what it shows, up to the bottom of the screen
		val panel = Modifier
			.padding(top = NocturneSettingsDimens.ContentTop, bottom = NocturneSettingsDimens.ListBottom)
			.fillMaxWidth()
		when (val overlay = state.overlay) {
			is SettingsOverlay.Options -> NocturneSettingsOptions(overlay.item, actions, panel)
			is SettingsOverlay.Slider -> NocturneSettingsSlider(overlay.item, actions, panel)
			is SettingsOverlay.KeyCapture -> NocturneSettingsKeyCapture(overlay.item, actions, panel)
			is SettingsOverlay.Confirm, null -> NocturneSettingsItems(
				page = state.shownPage,
				actions = actions,
				focus = focus,
				modifier = Modifier
					.padding(top = NocturneSettingsDimens.ContentTop)
					.fillMaxSize(),
			)
		}
	}
}

/**
 * The items of [page] as cards in a list that keeps the focused card in place and scrolls under it. A subtitle
 * sample at the top stays in view.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NocturneSettingsItems(
	page: SettingsPage,
	actions: SettingsActions,
	focus: EmberSettingsFocus,
	modifier: Modifier,
) {
	val preview = page.items.firstOrNull() as? SettingItem.SubtitlePreview
	val density = LocalDensity.current
	val pivot = remember(density) { EmberPivot(with(density) { NocturneSettingsDimens.ListPivot.toPx() }) }

	Column(modifier = modifier) {
		if (preview != null) {
			NocturneSubtitlePreview(preview, Modifier.padding(bottom = NocturneSettingsDimens.ItemGap))
		}

		key(page.id) {
			DisposableEffect(Unit) {
				onDispose { focus.itemsFocused = false }
			}

			val links = NocturneItemLinks(page, actions, focus)
			CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
				Column(
					verticalArrangement = Arrangement.spacedBy(NocturneSettingsDimens.ItemGap),
					modifier = Modifier
						.fillMaxSize()
						.onFocusChanged { focus.itemsFocused = it.hasFocus }
						.onPreviewKeyEvent { event ->
							val left = event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft
							if (left) focus.leaveItems()
							left
						}
						.focusGroup()
						.verticalScroll(rememberScrollState())
						.padding(bottom = NocturneSettingsDimens.ListBottom),
				) {
					if (page.loading) {
						Text(
							text = stringResource(R.string.loading),
							style = NocturneText.Message,
							modifier = Modifier
								.padding(horizontal = NocturneSettingsDimens.ItemPadding)
								.focusProperties {
									up = FocusRequester.Cancel
									down = FocusRequester.Cancel
								}
								.focusRequester(focus.loading)
								.focusable(),
						)
					}

					page.sections.forEachIndexed { index, section ->
						NocturneSettingsSection(section, first = index == 0, skip = preview, links = links)
					}
				}
			}
		}
	}
}

/**
 * Links the items of a page to their actions and to focus: the first and last item that can take focus keep it
 * from leaving the list.
 */
private class NocturneItemLinks(
	private val page: SettingsPage,
	private val actions: SettingsActions,
	private val focus: EmberSettingsFocus,
) {
	private val reachable = page.items.filter { it.interactive }
	private val first = reachable.firstOrNull()?.id
	private val last = reachable.lastOrNull()?.id

	fun activate(item: SettingItem) = actions.activate(item)

	fun modifier(item: SettingItem): Modifier {
		if (!item.interactive) return Modifier

		return Modifier
			.focusProperties {
				if (item.id == first) up = FocusRequester.Cancel
				if (item.id == last) down = FocusRequester.Cancel
			}
			.focusRequester(focus.itemRequester(page, item))
			.onFocusChanged { if (it.isFocused) focus.focused(page, item) }
	}
}

/**
 * A section of a page: its title in small capitals, its cards and the note under them.
 */
@Composable
private fun NocturneSettingsSection(
	section: SettingsSection,
	first: Boolean,
	skip: SettingItem?,
	links: NocturneItemLinks,
) {
	section.title?.let { title ->
		Text(
			text = title.text().uppercase(),
			style = NocturneSettingsText.Section,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(
				start = NocturneSettingsDimens.ItemPadding,
				top = if (first) 0.dp else NocturneSettingsDimens.SectionGap,
			),
		)
	}

	section.items.forEach { item ->
		if (item != skip) {
			NocturneSettingsItem(
				item = item,
				onClick = { links.activate(item) },
				modifier = links.modifier(item),
			)
		}
	}

	section.note?.let { note ->
		Text(
			text = note.text(),
			style = NocturneSettingsText.Summary,
			color = NocturneColors.TextSecondary,
			modifier = Modifier.padding(horizontal = NocturneSettingsDimens.ItemPadding),
		)
	}
}
