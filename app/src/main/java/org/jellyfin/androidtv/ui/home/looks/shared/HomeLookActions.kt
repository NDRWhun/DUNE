package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.compose.runtime.Stable

/**
 * What a home look can do. The home screen implements these with the existing screens and navigation, so the
 * looks only draw and handle focus.
 */
@Stable
interface HomeLookActions {
	/**
	 * Opens the details of an item, or the folder of a season or collection.
	 */
	fun openItem(item: LookItem)

	/**
	 * Plays an item from where it was left (minus the resume preroll setting), like the Resume button of the
	 * details screen. A series or season plays its first episode that wasn't watched yet. Items that don't play
	 * directly (see [playsDirectly]), and series without an episode left to watch, open like [openItem].
	 */
	fun playItem(item: LookItem)

	/**
	 * Adds an item to the user's favorites or removes it, for example with a watchlist button. When the server
	 * saved it, [LookItem.favorite] changes everywhere in the state and [HomeLooksState.favorites] reloads. When
	 * it fails, nothing changes and a message shows.
	 */
	fun setFavorite(item: LookItem, favorite: Boolean)

	/**
	 * Opens a library with the existing library screens.
	 */
	fun openLibrary(library: LookLibrary)

	/**
	 * Loads [HomeLooksState.libraryContent] for a library, for looks that show one library at a time. Call it
	 * each time the look shows a library: content that loaded in the last 5 minutes isn't loaded again. A load
	 * that stopped when the home screen hid goes on when it shows again. When nothing could be loaded the
	 * content is [LookLibraryContent.failed], and [retry] or this function tries again.
	 */
	fun loadLibrary(library: LookLibrary)

	fun openSearch()
	fun openFavorites()

	/**
	 * Opens the Live TV guide. Only offer it when [HomeLooksState.hasLiveTv] is true.
	 */
	fun openLiveTv()

	/**
	 * Opens the app settings. Everything reloads when the home screen shows again.
	 */
	fun openSettings()

	/**
	 * Goes back to the user selection.
	 */
	fun switchUser()

	/**
	 * Opens the avatar picker, where users pick the picture of their profile. It is saved on the server, and the
	 * look shows it when the home screen shows again.
	 */
	fun changeAvatar()

	/**
	 * Loads everything again, for example after an error.
	 */
	fun retry()
}

/**
 * Actions that do nothing, for previews and screenshot tests.
 */
@Suppress("TooManyFunctions")
object NoLookActions : HomeLookActions {
	override fun openItem(item: LookItem) = Unit
	override fun playItem(item: LookItem) = Unit
	override fun setFavorite(item: LookItem, favorite: Boolean) = Unit
	override fun openLibrary(library: LookLibrary) = Unit
	override fun loadLibrary(library: LookLibrary) = Unit
	override fun openSearch() = Unit
	override fun openFavorites() = Unit
	override fun openLiveTv() = Unit
	override fun openSettings() = Unit
	override fun switchUser() = Unit
	override fun changeAvatar() = Unit
	override fun retry() = Unit
}
