package org.jellyfin.androidtv.ui.settings

import androidx.annotation.StringRes
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.constant.GridDirection
import org.jellyfin.androidtv.constant.ImageType
import org.jellyfin.androidtv.constant.PosterSize
import org.jellyfin.androidtv.preference.LibraryPreferences
import org.jellyfin.androidtv.preference.LiveTvPreferences
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.AppLanguage
import org.jellyfin.androidtv.preference.constant.LiveTvChannelOrder
import org.jellyfin.androidtv.preference.constant.RatingType
import org.jellyfin.androidtv.preference.constant.ScreensaverSortBy
import org.jellyfin.androidtv.preference.constant.WatchedIndicatorBehavior
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * How the app looks outside the home screen: the language, backgrounds, images and the badges on cards. The colours
 * come with the look.
 */
internal fun SettingsStores.appearancePage() = categoryPage(SettingsCategory.APPEARANCE) {
	val backdrops = user[UserPreferences.backdropEnabled]

	section {
		choice(
			binding = user.bindEnum(UserPreferences.appLanguage),
			title = res(R.string.pref_language),
			summary = res(R.string.look_settings_language_summary),
			options = AppLanguage.entries.map {
				ChoiceOption(it, if (it == AppLanguage.SYSTEM_DEFAULT) res(R.string.look_settings_language_system) else raw(it.displayName))
			},
			pick = { language ->
				if (language == user[UserPreferences.appLanguage]) {
					SettingOutcome.Done
				} else {
					SettingOutcome.Ask(
						restartConfirmation(R.string.look_settings_language_restart),
						SettingsCommand.ChangeLanguage(language),
					)
				}
			},
		)
	}

	section(title = res(R.string.look_settings_backgrounds)) {
		toggle(
			binding = user.bindValue(UserPreferences.backdropEnabled),
			title = res(R.string.lbl_show_backdrop),
			summary = res(R.string.pref_show_backdrop_description),
		)
		slider(
			binding = user.bindValue(UserPreferences.backdropFadingIntensity).map(
				read = { fading: Float -> (fading * PERCENT).roundToInt() },
				write = { percent: Int -> percent / PERCENT },
			),
			title = res(R.string.lbl_backdrop_fading),
			range = 0..100 step 10,
			format = ::percent,
			enabled = backdrops,
		)
		choice(
			binding = user.bindValue(UserPreferences.imageQuality),
			title = res(R.string.image_quality),
			options = listOf(
				ChoiceOption("low", res(R.string.image_quality_low)),
				ChoiceOption("normal", res(R.string.image_quality_normal)),
				ChoiceOption("high", res(R.string.image_quality_high)),
			),
		)
	}

	section(title = res(R.string.look_settings_badges)) {
		choice(
			// "When the item is watched" never did anything else than "Always", so it shows as that
			binding = user.bindEnum(UserPreferences.watchedIndicatorBehavior).map(
				read = { behavior: WatchedIndicatorBehavior ->
					if (behavior == WatchedIndicatorBehavior.HIDE_UNWATCHED) WatchedIndicatorBehavior.ALWAYS else behavior
				},
				write = { behavior: WatchedIndicatorBehavior -> behavior },
			),
			title = res(R.string.pref_watched_indicator),
			options = enumOptions(WatchedIndicatorBehavior.entries, except = setOf(WatchedIndicatorBehavior.HIDE_UNWATCHED)),
		)
		toggle(user.bindValue(UserPreferences.showResolutionBadge), res(R.string.pref_show_resolution_badge))
		choice(
			binding = user.bindEnum(UserPreferences.defaultRatingType),
			title = res(R.string.pref_default_rating),
			options = enumOptions(RatingType.entries),
		)
	}
}

/**
 * The libraries: how each one shows, theme music, Live TV and what can be done with media.
 */
@Suppress("LongMethod")
internal fun SettingsStores.librariesPage(data: SettingsData) = categoryPage(SettingsCategory.LIBRARIES) {
	val themeMusic = userSettings[userSettings.themeSongsEnabled]

	section(title = res(R.string.look_settings_library_display)) {
		// Like the old screen: libraries with a grid of their own, without the guide, and with settings to keep
		for (library in data.libraries.filter { it.gridView && !it.liveTv && it.displayPreferencesId != null }) {
			link("library_${library.id}", raw(library.name), SettingsRoute.Library(library.id))
		}
	}

	section(title = res(R.string.look_settings_theme_music)) {
		toggle(userSettings.bindValue(userSettings.themeSongsEnabled), res(R.string.look_settings_theme_music_play))
		slider(
			binding = userSettings.bindValue(userSettings.themesongvolume),
			title = res(R.string.look_settings_theme_music_volume),
			range = 5..100 step 5,
			format = ::percent,
			enabled = themeMusic,
		)
		toggle(
			binding = userSettings.bindValue(userSettings.themeSongsMovies),
			title = res(R.string.look_settings_theme_music_movies),
			enabled = themeMusic,
		)
		toggle(
			binding = userSettings.bindValue(userSettings.themeSongsSeries),
			title = res(R.string.look_settings_theme_music_series),
			enabled = themeMusic,
		)
		toggle(
			binding = userSettings.bindValue(userSettings.themeSongsEpisodes),
			title = res(R.string.look_settings_theme_music_episodes),
			enabled = themeMusic,
		)
		toggle(
			binding = userSettings.bindValue(userSettings.themeSongsArchiveFallback),
			title = res(R.string.look_settings_theme_music_online),
			summary = res(R.string.look_settings_theme_music_online_summary),
			enabled = themeMusic,
		)
	}

	section(title = res(R.string.lbl_live_tv)) {
		if (data.libraries.any { it.liveTv }) {
			link("live_tv_guide", res(R.string.live_tv_preferences), SettingsRoute.LiveTvGuide)
		}
		toggle(
			binding = user.bindValue(UserPreferences.liveTvDirectPlayEnabled),
			title = res(R.string.lbl_direct_stream_live),
			summary = res(R.string.pref_direct_stream_live_on),
			summaryOff = res(R.string.pref_direct_stream_live_off),
		)
	}

	// "Show premieres" isn't here: nothing reads it
	section {
		toggle(
			binding = user.bindValue(UserPreferences.mediaManagementEnabled),
			title = res(R.string.pref_enable_media_management),
			summary = res(R.string.pref_enable_media_management_description),
		)
	}
}

/**
 * How one library shows its titles. The settings are kept on the server, so the page waits for [store] to load.
 */
internal fun libraryPage(library: SettingsLibrary, store: LibraryPreferences?) =
	settingsPage("library_${library.id}", raw(library.name), loading = store == null) {
		if (store == null) return@settingsPage
		section {
			choice(store.bindEnum(LibraryPreferences.posterSize), res(R.string.lbl_image_size), enumOptions(PosterSize.entries))
			choice(store.bindEnum(LibraryPreferences.imageType), res(R.string.lbl_image_type), enumOptions(ImageType.entries))
			choice(store.bindEnum(LibraryPreferences.gridDirection), res(R.string.grid_direction), enumOptions(GridDirection.entries))
			toggle(
				binding = store.bindValue(LibraryPreferences.showItemTitlesOnFocus),
				title = res(R.string.show_item_titles_on_focus),
				summary = res(R.string.show_item_titles_on_focus_description),
			)
			if (library.viewSelection) {
				toggle(
					binding = store.bindValue(LibraryPreferences.enableSmartScreen),
					title = res(R.string.enable_smart_view),
					summary = res(R.string.enable_smart_view_description),
				)
			}
		}
	}

/**
 * The options of the Live TV guide. They are kept on the server, so the page waits for them to load.
 */
internal fun SettingsStores.liveTvGuidePage(loaded: Boolean) =
	settingsPage("live_tv_guide", res(R.string.live_tv_preferences), loading = !loaded) {
		section {
			choice(
				binding = liveTv.bindValue(LiveTvPreferences.channelOrder).map(
					read = { order: String -> LiveTvChannelOrder.fromString(order) },
					write = { order: LiveTvChannelOrder -> order.stringValue },
				),
				title = res(R.string.lbl_sort_by),
				options = enumOptions(LiveTvChannelOrder.entries),
			)
			toggle(liveTv.bindValue(LiveTvPreferences.favsAtTop), res(R.string.lbl_start_favorites))
			toggle(liveTv.bindValue(LiveTvPreferences.colorCodeGuide), res(R.string.lbl_colored_backgrounds))
		}

		// The guide doesn't show a Live indicator, so it has no setting
		section(title = res(R.string.lbl_show_indicators)) {
			toggle(liveTv.bindValue(LiveTvPreferences.showHDIndicator), res(R.string.lbl_hd_programs))
			toggle(liveTv.bindValue(LiveTvPreferences.showNewIndicator), res(R.string.lbl_new_episodes))
			toggle(liveTv.bindValue(LiveTvPreferences.showPremiereIndicator), res(R.string.lbl_premieres))
			toggle(liveTv.bindValue(LiveTvPreferences.showRepeatIndicator), res(R.string.lbl_repeat_episodes))
		}
	}

/**
 * The in-app screensaver. The order and the age limits also apply to the Android TV screensaver.
 */
@Suppress("MagicNumber")
internal fun SettingsStores.screensaverPage() = categoryPage(SettingsCategory.SCREENSAVER) {
	val inApp = user[UserPreferences.screensaverInAppEnabled]

	section(note = res(R.string.look_settings_screensaver_note)) {
		toggle(
			binding = user.bindValue(UserPreferences.screensaverInAppEnabled),
			title = res(R.string.pref_screensaver_inapp_enabled),
			summary = res(R.string.pref_screensaver_inapp_enabled_description),
		)
		choice(
			binding = user.bindValue(UserPreferences.screensaverInAppTimeout),
			title = res(R.string.pref_screensaver_inapp_timeout),
			options = SCREENSAVER_TIMEOUTS.map { ChoiceOption(it.inWholeMilliseconds, timeout(it)) },
			enabled = inApp,
		)
		choice(
			binding = user.bindEnum(UserPreferences.screensaverSortBy),
			title = res(R.string.pref_screensaver_sort_by),
			options = enumOptions(ScreensaverSortBy.entries),
		)
		toggle(
			binding = user.bindValue(UserPreferences.screensaverAgeRatingRequired),
			title = res(R.string.pref_screensaver_ageratingrequired_title),
			summary = res(R.string.pref_screensaver_ageratingrequired_enabled),
			summaryOff = res(R.string.pref_screensaver_ageratingrequired_disabled),
		)
		choice(
			binding = user.bindValue(UserPreferences.screensaverAgeRatingMax),
			title = res(R.string.pref_screensaver_ageratingmax),
			options = buildList {
				add(ChoiceOption(0, res(R.string.pref_screensaver_ageratingmax_zero)))
				listOf(5, 10, 13, 14, 16, 18, 21).forEach { add(ChoiceOption(it, res(R.string.pref_screensaver_ageratingmax_entry, it))) }
				add(ChoiceOption(-1, res(R.string.pref_screensaver_ageratingmax_unlimited)))
			},
		)
	}
}

/**
 * The question before a change that restarts the app, with [message] saying why.
 */
internal fun restartConfirmation(@StringRes message: Int, @StringRes cancel: Int = R.string.lbl_cancel) = SettingsConfirmation(
	question = res(R.string.look_settings_restart_question),
	message = res(message),
	confirm = res(R.string.restart_now),
	cancel = res(cancel),
)

@Suppress("MagicNumber")
private val SCREENSAVER_TIMEOUTS = listOf(30.seconds, 1.minutes, 2.5.minutes, 5.minutes, 10.minutes, 15.minutes, 30.minutes)

private const val PERCENT = 100f
private const val SECONDS_PER_MINUTE = 60.0

/**
 * A screensaver timeout, like "30 seconds" or "2.5 minutes".
 */
private fun timeout(duration: Duration): SettingText {
	val seconds = duration.inWholeSeconds.toInt()
	if (seconds < SECONDS_PER_MINUTE) return SettingText.Plural(R.plurals.seconds, seconds)
	val minutes = seconds / SECONDS_PER_MINUTE
	return SettingText.Plural(R.plurals.minutes, minutes.toInt(), formatNumber(minutes))
}
