package org.jellyfin.androidtv.ui.home.looks.ember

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.shared.LookBackHandler
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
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
 * Sizes and places of the Ember settings, on the 960x540 dp screen of a TV.
 */
internal object EmberSettingsDimens {
	/**
	 * Left edge of the title and of the category names.
	 */
	val TitleStart = 88.dp
	val HeaderTop = 38.dp
	val HeaderHeight = 48.dp

	/**
	 * The category list: pills from x 74 to 288, on a 34 dp pitch from y 124.
	 */
	val CategoriesStart = 74.dp
	val CategoriesTop = 124.dp
	val CategoryWidth = 214.dp
	val CategoryGap = 2.dp

	/**
	 * The items: pills from x 354 to 912, with their text at x 368 and the first one at y 124.
	 */
	val DetailsStart = 354.dp
	val DetailsWidth = 558.dp
	val ContentTop = 22.dp
	val ListTop = 16.dp
	val ListBottom = 48.dp
	val ItemPadding = 14.dp
	val ItemPaddingVertical = 8.dp
	val SectionGap = 16.dp
	val IconSize = 48.dp
	val IconGap = 16.dp

	/**
	 * Where a list keeps its focused item, from the top of the list.
	 */
	val ListPivot = 96.dp

	val ItemShape = RoundedCornerShape(16.dp)
}

/**
 * The settings in the Ember look: the categories on the left, the items of the shown one on the right, on black.
 * Focus moves from a category to its items with Right or OK, and back with Left or Back. A choice, a slider or a
 * button to assign shows in place of the items; a question covers the whole screen.
 */
@Composable
internal fun EmberSettings(
	state: SettingsUiState,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val focus = remember { EmberSettingsFocus() }
	val page = state.shownPage
	val overlayShown = state.overlay != null
	val category by rememberUpdatedState(state.category)

	LookBackHandler {
		// Back from the items of a category goes to the list first, like the menus of the look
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
			.background(EmberColors.Background),
	) {
		val confirmation = (state.overlay as? SettingsOverlay.Confirm)?.confirmation
		if (confirmation != null) {
			EmberSettingsConfirmation(confirmation, actions)
		} else {
			Box(
				contentAlignment = Alignment.CenterStart,
				modifier = Modifier
					.padding(start = EmberSettingsDimens.TitleStart, top = EmberSettingsDimens.HeaderTop)
					.height(EmberSettingsDimens.HeaderHeight),
			) {
				Text(text = stringResource(R.string.lbl_settings), style = EmberText.TileTitle, maxLines = 1)
			}

			EmberSettingsCategories(state, actions, focus)
			EmberSettingsDetails(state, actions, focus)
		}
	}
}

/**
 * Where focus is in the Ember settings: in the category list, or on the items of the shown page and what shows
 * over them. It remembers the focused item of every page, to come back to it.
 */
@Stable
internal class EmberSettingsFocus {
	private val categories = mutableMapOf<SettingsCategory, FocusRequester>()
	private val items = mutableMapOf<String, FocusRequester>()
	private val lastItems = mutableMapOf<String, String>()

	/**
	 * Focus for the text that shows while a page loads, so focus stays with the items meanwhile.
	 */
	val loading = FocusRequester()

	/**
	 * True while focus is on the items of the shown page, or on what shows over them.
	 */
	var inItems by mutableStateOf(false)
		private set

	/**
	 * True while one of the items has focus. The list of items keeps it up to date.
	 */
	var itemsFocused = false

	/**
	 * Focus for the row of [category] in the list.
	 */
	fun categoryRequester(category: SettingsCategory): FocusRequester = categories.getOrPut(category) { FocusRequester() }

	/**
	 * Focus for [item] of [page].
	 */
	fun itemRequester(page: SettingsPage, item: SettingItem): FocusRequester =
		items.getOrPut("${page.id}/${item.id}") { FocusRequester() }

	/**
	 * Remembers [item] as the focused item of [page].
	 */
	fun focused(page: SettingsPage, item: SettingItem) {
		lastItems[page.id] = item.id
	}

	/**
	 * Moves focus to the items of the shown page.
	 */
	fun enterItems() {
		inItems = true
	}

	/**
	 * Moves focus back to the category list.
	 */
	fun leaveItems() {
		inItems = false
	}

	/**
	 * Moves focus to the row of [category], once it is placed.
	 */
	suspend fun focusCategory(category: SettingsCategory) {
		withFrameNanos { }
		categoryRequester(category).awaitRequestFocus()
	}

	/**
	 * Moves focus to the item of [page] that was focused last, unless an item has focus already. Focus goes back
	 * to the category list when nothing on the page can take it.
	 */
	suspend fun focusItems(page: SettingsPage) {
		// Wait for the items to be placed, and for focus to leave the ones that are gone
		withFrameNanos { }
		if (itemsFocused) return

		val target = if (page.loading) loading else targetItem(page)?.let { itemRequester(page, it) }
		if (target == null || !target.awaitRequestFocus()) inItems = false
	}

	/**
	 * The item focused last on [page], or the nearest one that can take focus when it can't any more.
	 */
	private fun targetItem(page: SettingsPage): SettingItem? {
		val items = page.items
		val last = items.indexOfFirst { it.id == lastItems[page.id] }
		if (last >= 0) {
			items.drop(last).firstOrNull { it.interactive }?.let { return it }
			items.take(last).lastOrNull { it.interactive }?.let { return it }
		}
		return items.firstOrNull { it.interactive }
	}
}

/**
 * How a category name shows: white text at the left of a pill as wide as the list.
 */
private val CategoryPill = EmberPillStyle(
	text = EmberText.RowTitle,
	idle = EmberColors.TextPrimary,
	alignment = Alignment.CenterStart,
	padding = EmberSettingsDimens.ItemPadding,
)

/**
 * The categories. The focused one shows its items; Right or OK moves focus to them.
 */
@Composable
private fun EmberSettingsCategories(
	state: SettingsUiState,
	actions: SettingsActions,
	focus: EmberSettingsFocus,
) {
	Column(
		verticalArrangement = Arrangement.spacedBy(EmberSettingsDimens.CategoryGap),
		modifier = Modifier
			.padding(start = EmberSettingsDimens.CategoriesStart, top = EmberSettingsDimens.CategoriesTop)
			.onPreviewKeyEvent { event ->
				val right = event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight
				if (right) focus.enterItems()
				right
			}
			.focusGroup(),
	) {
		state.categories.forEachIndexed { index, category ->
			EmberPill(
				text = stringResource(category.title),
				selected = category == state.category,
				onClick = focus::enterItems,
				style = CategoryPill,
				modifier = Modifier
					.width(EmberSettingsDimens.CategoryWidth)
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
 * The right side: the icon and title of the shown page, then its items, or what shows in their place.
 */
@Composable
private fun EmberSettingsDetails(
	state: SettingsUiState,
	actions: SettingsActions,
	focus: EmberSettingsFocus,
) {
	Column(
		modifier = Modifier
			.padding(start = EmberSettingsDimens.DetailsStart)
			.width(EmberSettingsDimens.DetailsWidth)
			.fillMaxHeight(),
	) {
		Row(
			horizontalArrangement = Arrangement.spacedBy(EmberSettingsDimens.IconGap),
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.padding(start = EmberSettingsDimens.ItemPadding, top = EmberSettingsDimens.HeaderTop)
				.height(EmberSettingsDimens.HeaderHeight),
		) {
			Image(
				painter = painterResource(settingsIcon(HomeStyle.EMBER, state.category)),
				contentDescription = null,
				modifier = Modifier.size(EmberSettingsDimens.IconSize),
			)
			Text(
				text = state.shownPage.title.text(),
				style = EmberText.TileTitle,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
		}

		val content = Modifier
			.padding(top = EmberSettingsDimens.ContentTop)
			.fillMaxSize()
		when (val overlay = state.overlay) {
			is SettingsOverlay.Options -> EmberSettingsOptions(overlay.item, actions, content)
			is SettingsOverlay.Slider -> EmberSettingsSlider(overlay.item, actions, content)
			is SettingsOverlay.KeyCapture -> EmberSettingsKeyCapture(overlay.item, actions, content)
			is SettingsOverlay.Confirm, null -> EmberSettingsItems(state.shownPage, actions, focus, content)
		}
	}
}

/**
 * The items of [page] in a list that keeps the focused item in place and scrolls under it. A subtitle sample at
 * the top stays in view.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmberSettingsItems(
	page: SettingsPage,
	actions: SettingsActions,
	focus: EmberSettingsFocus,
	modifier: Modifier,
) {
	val preview = page.items.firstOrNull() as? SettingItem.SubtitlePreview
	val density = LocalDensity.current
	val pivot = remember(density) { EmberPivot(with(density) { EmberSettingsDimens.ListPivot.toPx() }) }

	Column(modifier = modifier) {
		if (preview != null) EmberSubtitlePreview(preview, Modifier.padding(top = EmberSettingsDimens.ListTop))

		key(page.id) {
			DisposableEffect(Unit) {
				onDispose { focus.itemsFocused = false }
			}

			val links = EmberItemLinks(page, actions, focus)
			CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
				Column(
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
						.padding(top = EmberSettingsDimens.ListTop, bottom = EmberSettingsDimens.ListBottom),
				) {
					if (page.loading) {
						Text(
							text = stringResource(R.string.loading),
							style = EmberText.Message,
							modifier = Modifier
								.padding(horizontal = EmberSettingsDimens.ItemPadding)
								.focusProperties {
									up = FocusRequester.Cancel
									down = FocusRequester.Cancel
								}
								.focusRequester(focus.loading)
								.focusable(),
						)
					}

					page.sections.forEachIndexed { index, section ->
						EmberSettingsSection(section, first = index == 0, skip = preview, links = links)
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
private class EmberItemLinks(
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
 * A section of a page: its title, its items and the note under them, without dividers.
 */
@Composable
private fun EmberSettingsSection(
	section: SettingsSection,
	first: Boolean,
	skip: SettingItem?,
	links: EmberItemLinks,
) {
	section.title?.let { title ->
		Text(
			text = title.text(),
			style = EmberText.Meta,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(
				start = EmberSettingsDimens.ItemPadding,
				top = if (first) 0.dp else EmberSettingsDimens.SectionGap,
				bottom = EmberSettingsDimens.ItemPaddingVertical / 2,
			),
		)
	}

	section.items.forEach { item ->
		if (item != skip) {
			EmberSettingsItem(
				item = item,
				onClick = { links.activate(item) },
				modifier = links.modifier(item),
			)
		}
	}

	section.note?.let { note ->
		Text(
			text = note.text(),
			style = EmberText.Meta,
			color = EmberColors.TextSecondary,
			modifier = Modifier.padding(
				start = EmberSettingsDimens.ItemPadding,
				end = EmberSettingsDimens.ItemPadding,
				top = EmberSettingsDimens.ItemPaddingVertical / 2,
			),
		)
	}
}
