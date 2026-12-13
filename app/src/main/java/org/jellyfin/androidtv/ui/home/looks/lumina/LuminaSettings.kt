@file:OptIn(ExperimentalFoundationApi::class)

package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.paint
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import org.jellyfin.androidtv.ui.settings.SettingsPage
import org.jellyfin.androidtv.ui.settings.SettingsSection
import org.jellyfin.androidtv.ui.settings.SettingsUiState
import org.jellyfin.androidtv.ui.settings.interactive
import org.jellyfin.androidtv.ui.settings.settingsIcon
import org.jellyfin.androidtv.ui.settings.text

/**
 * Sizes and places of the Lumina settings, on the 960x540 dp screen of a TV. Everything sits in a column in the
 * middle of the screen.
 */
internal object LuminaSettingsDimens {
	/**
	 * The width of the rows and panels of the column.
	 */
	val ColumnWidth = 560.dp

	/**
	 * Room on both sides of the column for a focused row, which grows a little.
	 */
	val FocusRoom = 16.dp

	val HeaderTop = 32.dp
	val HeaderHeight = 48.dp
	val HeaderIcon = 30.dp
	val HeaderGap = 12.dp

	/**
	 * Space above the first row and below the last one, inside the list, so a focused row isn't cut off.
	 */
	val ListTop = 20.dp
	val ListBottom = 48.dp

	/**
	 * How close a focused row comes to the top and the bottom of the list before the list scrolls.
	 */
	val ScrollMarginTop = 24.dp
	val ScrollMarginBottom = 64.dp

	val CategoryGap = 8.dp
	val CategoryIcon = 26.dp
	val IconGap = 16.dp

	val SectionGap = 20.dp
	val SectionTitleGap = 8.dp
	val TextStart = 18.dp
}

/**
 * The settings in the Lumina look, over a deep blue picture: the categories as a list in the middle of the screen,
 * and the page of a category in their place once it is opened with OK. The items of a page are grouped on dark
 * blue panels; a choice, a slider, a button to assign and a question show on a panel over the page. Back goes from
 * a page to the categories, then closes the settings.
 */
@Composable
internal fun LuminaSettings(
	state: SettingsUiState,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	// What shows over a page, or a page opened from it, means the page was open already
	val focus = remember { LuminaSettingsFocus(inPage = state.overlay != null || state.subPage != null) }
	val page = state.shownPage
	val overlayShown = state.overlay != null
	val category by rememberUpdatedState(state.category)

	LookBackHandler {
		if (focus.inPage && state.overlay == null && state.subPage == null) focus.leavePage() else actions.back()
	}

	// The category list takes focus at the start, and again when the page closes. What shows over a page takes
	// focus itself.
	LaunchedEffect(focus.inPage, overlayShown) {
		if (!focus.inPage && !overlayShown) focus.focusCategory(category)
	}

	// Focus comes back to the page after another page opened or closed, or what showed over it closed
	LaunchedEffect(focus.inPage, page, overlayShown) {
		if (focus.inPage && !overlayShown) focus.focusPage(page)
	}

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(LuminaColors.Background)
			.paint(
				painter = painterResource(R.drawable.lumina_settings_background),
				sizeToIntrinsics = false,
				contentScale = ContentScale.Crop,
			),
	) {
		if (focus.inPage) {
			LuminaSettingsPage(state, actions, focus)
		} else {
			LuminaSettingsCategories(state, actions, focus)
		}

		state.overlay?.let { LuminaSettingsOverlay(it, actions) }
	}
}

/**
 * Where focus is in the Lumina settings: in the category list, or on the page of the shown category and what shows
 * over it. It remembers the focused item of every page, to come back to it.
 *
 * @param inPage true to start on the page of the shown category instead of the list
 */
@Stable
internal class LuminaSettingsFocus(inPage: Boolean = false) {
	private val categories = mutableMapOf<SettingsCategory, FocusRequester>()
	private val items = mutableMapOf<String, FocusRequester>()
	private val lastItems = mutableMapOf<String, String>()

	/**
	 * Focus for the header of a page that has nothing to focus yet, because it loads, or nothing at all. Focus
	 * stays on the page meanwhile, so Back returns to the categories.
	 */
	val header = FocusRequester()

	/**
	 * True while the page of the shown category is open, in place of the category list.
	 */
	var inPage by mutableStateOf(inPage)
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
	 * Opens the page of the shown category.
	 */
	fun openPage() {
		inPage = true
	}

	/**
	 * Closes the page and goes back to the category list.
	 */
	fun leavePage() {
		inPage = false
	}

	/**
	 * Moves focus to the row of [category], once it is placed.
	 */
	suspend fun focusCategory(category: SettingsCategory) {
		withFrameNanos { }
		categoryRequester(category).awaitRequestFocus()
	}

	/**
	 * Moves focus to the item of [page] that was focused last, unless an item has focus already, or to the header
	 * when nothing on the page can take it. The category list comes back if even that fails.
	 */
	suspend fun focusPage(page: SettingsPage) {
		// Wait for the items to be placed, and for focus to leave the ones that are gone
		withFrameNanos { }
		if (itemsFocused) return

		val target = targetItem(page)?.let { itemRequester(page, it) } ?: header
		if (!target.awaitRequestFocus()) inPage = false
	}

	/**
	 * The item focused last on [page], or the nearest one that can take focus when it can't any more. Null while
	 * the page loads, or when nothing on it can take focus.
	 */
	private fun targetItem(page: SettingsPage): SettingItem? {
		if (page.loading) return null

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
 * True when focus waits on the header of [this] page: it loads, or nothing on it can take focus.
 */
private val SettingsPage.focusesHeader: Boolean
	get() = loading || items.none { it.interactive }

/**
 * The category list under the title. Focus on a category shows it, OK opens its page.
 */
@Composable
private fun LuminaSettingsCategories(
	state: SettingsUiState,
	actions: SettingsActions,
	focus: LuminaSettingsFocus,
) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier.fillMaxSize(),
	) {
		LuminaSettingsHeader(title = stringResource(R.string.lbl_settings))

		LuminaSettingsList(
			verticalArrangement = Arrangement.spacedBy(LuminaSettingsDimens.CategoryGap),
			modifier = Modifier.focusGroup(),
		) {
			state.categories.forEachIndexed { index, category ->
				LuminaSettingsRow(
					onClick = focus::openPage,
					container = LuminaSettingsColors.Panel,
					modifier = Modifier
						.focusProperties {
							if (index == 0) up = FocusRequester.Cancel
							if (index == state.categories.lastIndex) down = FocusRequester.Cancel
						}
						.focusRequester(focus.categoryRequester(category))
						.onFocusChanged { if (it.isFocused) actions.showCategory(category) },
				) {
					Image(
						painter = painterResource(settingsIcon(HomeStyle.LUMINA, category)),
						contentDescription = null,
						modifier = Modifier.size(LuminaSettingsDimens.CategoryIcon),
					)
					Text(
						text = stringResource(category.title),
						style = LuminaSettingsText.Category,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier
							.padding(start = LuminaSettingsDimens.IconGap)
							.weight(1f),
					)
					LuminaChevron()
				}
			}
		}
	}
}

/**
 * The title at the top of the column, with the icon of the category on a page. It takes focus while the page has
 * nothing else to focus.
 */
@Composable
private fun LuminaSettingsHeader(
	title: String,
	modifier: Modifier = Modifier,
	@DrawableRes icon: Int? = null,
) {
	Row(
		horizontalArrangement = Arrangement.spacedBy(LuminaSettingsDimens.HeaderGap, Alignment.CenterHorizontally),
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.padding(top = LuminaSettingsDimens.HeaderTop)
			.width(LuminaSettingsDimens.ColumnWidth)
			.height(LuminaSettingsDimens.HeaderHeight),
	) {
		icon?.let {
			Image(
				painter = painterResource(it),
				contentDescription = null,
				modifier = Modifier.size(LuminaSettingsDimens.HeaderIcon),
			)
		}
		Text(text = title, style = LuminaSettingsText.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
	}
}

/**
 * A list in the middle of the screen that scrolls just enough to keep the focused row in view. It has room on all
 * sides for a focused row, which grows a little.
 */
@Composable
private fun ColumnScope.LuminaSettingsList(
	modifier: Modifier = Modifier,
	verticalArrangement: Arrangement.Vertical = Arrangement.Top,
	content: @Composable ColumnScope.() -> Unit,
) {
	val density = LocalDensity.current
	val scrollSpec = remember(density) {
		with(density) {
			LuminaRowScrollSpec(LuminaSettingsDimens.ScrollMarginTop.toPx(), LuminaSettingsDimens.ScrollMarginBottom.toPx())
		}
	}

	CompositionLocalProvider(LocalBringIntoViewSpec provides scrollSpec) {
		Column(
			verticalArrangement = verticalArrangement,
			modifier = modifier
				.weight(1f)
				.width(LuminaSettingsDimens.ColumnWidth + LuminaSettingsDimens.FocusRoom * 2)
				.verticalScroll(rememberScrollState())
				.padding(
					start = LuminaSettingsDimens.FocusRoom,
					end = LuminaSettingsDimens.FocusRoom,
					top = LuminaSettingsDimens.ListTop,
					bottom = LuminaSettingsDimens.ListBottom,
				),
			content = content,
		)
	}
}

/**
 * The page of the shown category, or the page opened from it: the header, the subtitle sample that stays in view
 * when the page starts with one, and the sections on their panels.
 */
@Composable
private fun LuminaSettingsPage(
	state: SettingsUiState,
	actions: SettingsActions,
	focus: LuminaSettingsFocus,
) {
	val page = state.shownPage
	val preview = page.items.firstOrNull() as? SettingItem.SubtitlePreview

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier.fillMaxSize(),
	) {
		LuminaSettingsHeader(
			title = page.title.text(),
			icon = settingsIcon(HomeStyle.LUMINA, state.category),
			modifier = Modifier
				.focusProperties {
					up = FocusRequester.Cancel
					down = FocusRequester.Cancel
				}
				.focusRequester(focus.header)
				.focusable(enabled = page.focusesHeader),
		)

		if (preview != null) {
			LuminaSubtitlePreview(
				item = preview,
				modifier = Modifier
					.padding(top = LuminaSettingsDimens.SectionTitleGap)
					.width(LuminaSettingsDimens.ColumnWidth),
			)
		}

		LuminaPageItems(page, preview, actions, focus)
	}
}

/**
 * The sections of [page] in a list under the header, without the subtitle [preview] that shows above it.
 */
@Composable
private fun ColumnScope.LuminaPageItems(
	page: SettingsPage,
	preview: SettingItem.SubtitlePreview?,
	actions: SettingsActions,
	focus: LuminaSettingsFocus,
) {
	key(page.id) {
		DisposableEffect(Unit) {
			onDispose { focus.itemsFocused = false }
		}

		val links = LuminaItemLinks(page, actions, focus)
		LuminaSettingsList(
			modifier = Modifier
				.onFocusChanged { focus.itemsFocused = it.hasFocus }
				.focusGroup(),
		) {
			if (page.loading) {
				Text(
					text = stringResource(R.string.loading),
					style = LuminaText.Message,
					textAlign = TextAlign.Center,
					modifier = Modifier.fillMaxWidth(),
				)
			}

			// The sample of the subtitles shows above the list, a section with nothing else isn't there
			val sections = page.sections.filter { section ->
				section.items.any { it != preview } || section.title != null || section.note != null
			}
			sections.forEachIndexed { index, section ->
				LuminaSettingsSection(section, first = index == 0, skip = preview, links = links)
			}
		}
	}
}

/**
 * Links the items of a page to their actions and to focus: the first and last item that can take focus keep it
 * from leaving the list.
 */
private class LuminaItemLinks(
	private val page: SettingsPage,
	private val actions: SettingsActions,
	private val focus: LuminaSettingsFocus,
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
 * A section of a page: its title, its items on a rounded panel with thin lines between them, and the note under
 * the panel.
 */
@Composable
private fun LuminaSettingsSection(
	section: SettingsSection,
	first: Boolean,
	skip: SettingItem?,
	links: LuminaItemLinks,
) {
	val items = section.items.filter { it != skip }

	section.title?.let { title ->
		Text(
			text = title.text(),
			style = LuminaText.Label,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(
				start = LuminaSettingsDimens.TextStart,
				top = if (first) 0.dp else LuminaSettingsDimens.SectionGap,
				bottom = LuminaSettingsDimens.SectionTitleGap,
			),
		)
	}

	if (items.isNotEmpty()) {
		Column(
			modifier = Modifier
				.padding(top = if (first || section.title != null) 0.dp else LuminaSettingsDimens.SectionGap)
				.fillMaxWidth()
				.background(LuminaSettingsColors.Panel, LuminaSettingsShapes.Panel),
		) {
			items.forEachIndexed { index, item ->
				if (index > 0) LuminaDivider()
				LuminaSettingsItem(
					item = item,
					onClick = { links.activate(item) },
					modifier = links.modifier(item),
				)
			}
		}
	}

	section.note?.let { note ->
		Text(
			text = note.text(),
			style = LuminaText.Meta,
			modifier = Modifier.padding(
				start = LuminaSettingsDimens.TextStart,
				end = LuminaSettingsDimens.TextStart,
				top = LuminaSettingsDimens.SectionTitleGap,
			),
		)
	}
}

/**
 * A thin line between two items of a panel, indented like their text.
 */
@Composable
private fun LuminaDivider() {
	Box(
		modifier = Modifier
			.padding(horizontal = LuminaSettingsDimens.TextStart)
			.fillMaxWidth()
			.height(1.dp)
			.background(LuminaSettingsColors.Divider),
	)
}
