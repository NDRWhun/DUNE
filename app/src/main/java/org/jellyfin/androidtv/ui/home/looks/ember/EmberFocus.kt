package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester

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
	 * Whether a key was pressed on the look. Until then the user hasn't moved focus, so the look may move it, for
	 * example to keep the first title focused while rows that come before it are still loading.
	 */
	var keyPressed = false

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
 * Where focus is in the look.
 */
internal enum class EmberFocusArea {
	NONE,
	MENU,
	CONTENT,
}

/**
 * What Back does.
 */
internal enum class EmberBackAction {
	/**
	 * Back to the first title of the first row.
	 */
	TO_TOP,

	/**
	 * To the menu item of the page.
	 */
	TO_MENU,

	/**
	 * From the menu of another page to the home page.
	 */
	TO_HOME_PAGE,

	/**
	 * Not handled: the app shows its exit dialog.
	 */
	EXIT,
}

/**
 * Back goes to the top of the page, then to the menu, then (on another page) to the home page, and then on to
 * the exit dialog.
 *
 * @param atTop whether focus is on the first title of the first row, or on a message
 */
internal fun emberBackAction(area: EmberFocusArea, atTop: Boolean, page: EmberPage): EmberBackAction = when (area) {
	EmberFocusArea.CONTENT -> if (atTop) EmberBackAction.TO_MENU else EmberBackAction.TO_TOP
	EmberFocusArea.MENU -> if (page == EmberPage.HOME) EmberBackAction.EXIT else EmberBackAction.TO_HOME_PAGE
	EmberFocusArea.NONE -> EmberBackAction.TO_MENU
}
