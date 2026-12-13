package org.jellyfin.androidtv.ui.settings

import org.jellyfin.androidtv.preference.LibraryPreferences

/**
 * The settings pages of the home looks, built from the preference stores and the loaded [SettingsData]. Every page
 * is built again after a change, so values and the items that depend on them are always up to date.
 */
internal class SettingsDefinitions(private val stores: SettingsStores) {
	/**
	 * The categories in the list. The profile only shows while someone is signed in.
	 */
	fun categories(data: SettingsData) = SettingsCategory.entries.filter { it != SettingsCategory.PROFILE || data.signedIn }

	/**
	 * The page of [category].
	 */
	fun page(category: SettingsCategory, data: SettingsData): SettingsBuild = when (category) {
		SettingsCategory.PROFILE -> profilePage(data)
		SettingsCategory.HOME -> stores.homePage()
		SettingsCategory.PLAYBACK -> stores.playbackPage(data)
		SettingsCategory.SUBTITLES -> stores.subtitlesPage()
		SettingsCategory.AUDIO -> stores.audioPage(data)
		SettingsCategory.APPEARANCE -> stores.appearancePage()
		SettingsCategory.LIBRARIES -> stores.librariesPage(data)
		SettingsCategory.SCREENSAVER -> stores.screensaverPage()
		SettingsCategory.ACCOUNT -> stores.accountPage(data)
		SettingsCategory.ADVANCED -> stores.advancedPage(data)
		SettingsCategory.ABOUT -> aboutPage(data)
	}

	/**
	 * The page of [route], or null when what it shows is gone, like a removed server.
	 *
	 * @param library the display settings of the library [route] opens, null while they load
	 * @param liveTvLoaded true once the options of the Live TV guide are loaded
	 */
	fun subPage(route: SettingsRoute, data: SettingsData, library: LibraryPreferences?, liveTvLoaded: Boolean): SettingsBuild? =
		when (route) {
			is SettingsRoute.Library -> data.libraries.firstOrNull { it.id == route.id }?.let { libraryPage(it, library) }
			SettingsRoute.LiveTvGuide -> stores.liveTvGuidePage(liveTvLoaded)
			is SettingsRoute.Server -> data.servers.firstOrNull { it.id == route.id }?.let(::serverPage)
			is SettingsRoute.Account -> {
				val server = data.servers.firstOrNull { it.id == route.serverId }
				val account = server?.accounts?.firstOrNull { it.id == route.userId }
				if (server != null && account != null) storedAccountPage(server, account) else null
			}
		}
}
