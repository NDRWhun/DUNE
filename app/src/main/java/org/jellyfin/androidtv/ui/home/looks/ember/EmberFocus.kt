package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester

/**
 * Focus targets the menu and the rows hand focus to, and where focus is. It is saved with the screen (see
 * [saver]), so focus can come back to where it was.
 *
 * @param returnTo the menu item to focus when the screen shows again: it opened the screen that showed over this
 * one, for example search or the Live TV guide. Null when the screen was left from the rows: focus then goes back
 * to their current title.
 */
@Stable
internal class EmberFocus(val returnTo: EmberMenuItem? = null) {
	/**
	 * The current title of the focused row, or the button of a message.
	 */
	val content = FocusRequester()

	private val menuItems = EmberMenuItem.entries.associateWith { FocusRequester() }

	var area by mutableStateOf(EmberFocusArea.NONE)

	/**
	 * The menu item that was clicked last, until focus goes to the rows: the screen it opens shows over this one,
	 * and focus comes back to it. It is kept from the click on, because the app moves focus by itself while it
	 * opens the other screen.
	 */
	var picked: EmberMenuItem? = returnTo

	/**
	 * Whether a key was pressed on the look. Until then focus only moved by itself (the system can put it on the
	 * first menu item when the screen shows), so the look may still move it.
	 */
	var keyPressed by mutableStateOf(false)

	/**
	 * Whether the user moved focus somewhere: the look then leaves it there.
	 */
	val userMoved: Boolean
		get() = keyPressed && area != EmberFocusArea.NONE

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

	fun menu(item: EmberMenuItem): FocusRequester = menuItems.getValue(item)

	/**
	 * The menu item of a page.
	 */
	fun menu(page: EmberPage): FocusRequester = menu(page.menuItem)

	companion object {
		/**
		 * Saves the [picked] menu item, which focus goes back to.
		 */
		val saver: Saver<EmberFocus, String> = Saver(
			save = { focus -> focus.picked?.name },
			restore = { name -> EmberFocus(returnTo = EmberMenuItem.entries.firstOrNull { it.name == name }) },
		)
	}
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
