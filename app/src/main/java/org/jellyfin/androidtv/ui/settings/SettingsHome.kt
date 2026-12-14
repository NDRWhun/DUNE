package org.jellyfin.androidtv.ui.settings

import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.AppTheme
import org.jellyfin.androidtv.preference.constant.CarouselSortBy
import org.jellyfin.androidtv.preference.constant.ClockBehavior
import org.jellyfin.androidtv.preference.constant.GenreSortBy
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.preference.constant.homeStyle

/**
 * The signed-in user, with what can be done with the account: a new picture, another user, signing out.
 */
internal fun profilePage(data: SettingsData) = categoryPage(SettingsCategory.PROFILE) {
	section {
		add(SettingItem.Profile("profile", raw(data.user?.name.orEmpty()), data.user, data.serverName?.let(::raw)))
		action("change_avatar", res(R.string.look_profile_change_avatar), SettingsCommand.ChangeAvatar)
		action("switch_user", res(R.string.look_profile_switch_user), SettingsCommand.SwitchUser)
		action(
			id = "sign_out",
			title = res(R.string.lbl_sign_out),
			command = SettingsCommand.SignOut,
			confirmation = SettingsConfirmation(
				question = res(R.string.look_settings_sign_out_question),
				message = res(R.string.look_settings_sign_out_message),
				confirm = res(R.string.lbl_sign_out),
				cancel = res(R.string.lbl_cancel),
			),
		)
	}
}

/**
 * The home screen: its look, the featured titles, the rows and the clock. Only what the looks use is here; the
 * Classic home keeps its own settings.
 */
internal fun SettingsStores.homePage() = categoryPage(SettingsCategory.HOME) {
	section {
		choice(
			binding = lookBinding(),
			title = res(R.string.look_settings_look),
			summary = res(R.string.look_settings_look_summary),
			options = listOf(HomeStyle.EMBER, HomeStyle.LUMINA, HomeStyle.NOCTURNE, HomeStyle.CLASSIC)
				.map { ChoiceOption(it, res(it.nameRes)) },
		)
		val previews = user[UserPreferences.lookVideoPreviews]
		toggle(
			binding = user.bindValue(UserPreferences.lookVideoPreviews),
			title = res(R.string.pref_look_video_previews),
			summary = res(R.string.pref_look_video_previews_description),
		)
		toggle(
			binding = user.bindValue(UserPreferences.lookPreviewSound),
			title = res(R.string.look_settings_preview_sound),
			summary = res(R.string.look_settings_preview_sound_on),
			summaryOff = res(R.string.look_settings_preview_sound_off),
			enabled = previews,
		)
		slider(
			binding = user.bindValue(UserPreferences.lookPreviewVolume),
			title = res(R.string.look_settings_preview_volume),
			range = 10..100 step 10,
			format = ::percent,
			enabled = previews && user[UserPreferences.lookPreviewSound],
		)
	}

	section(title = res(R.string.look_settings_featured)) {
		choice(
			binding = user.bindEnum(UserPreferences.carouselSortBy),
			title = res(R.string.look_settings_featured_order),
			options = enumOptions(CarouselSortBy.entries),
		)
		toggle(user.bindValue(UserPreferences.carouselIncludeSeries), res(R.string.look_settings_featured_series))
	}

	section(title = res(R.string.look_settings_rows)) {
		multiChoice(
			id = "genre_rows",
			title = res(R.string.look_settings_genre_rows),
			summary = res(R.string.look_settings_genre_rows_summary),
			options = lookGenres().map { (name, preference) -> MultiOption(userSettings.bindValue(preference), raw(name)) },
		)
		choice(
			binding = user.bindEnum(UserPreferences.genreSortBy),
			title = res(R.string.look_settings_genre_order),
			options = enumOptions(GenreSortBy.entries),
		)
		toggle(
			binding = userSettings.bindValue(userSettings.showSuggestedMoviesRow),
			title = res(R.string.look_settings_recommendations),
			summary = res(R.string.look_settings_recommendations_on),
			summaryOff = res(R.string.look_settings_recommendations_off),
		)
		choice(
			binding = user.bindValue(UserPreferences.homeNextUpMaxDays),
			title = res(R.string.look_settings_next_up_cutoff),
			summary = res(R.string.look_settings_next_up_cutoff_summary),
			options = NEXT_UP_DAYS.map { days ->
				ChoiceOption(days, if (days == 0) res(R.string.lbl_never) else SettingText.Plural(R.plurals.days, days))
			},
		)
	}

	section {
		choice(
			binding = user.bindEnum(UserPreferences.clockBehavior),
			title = res(R.string.pref_clock_display),
			options = enumOptions(ClockBehavior.entries),
		)
	}
}

/**
 * Days after which a series that wasn't watched leaves Next up, 0 for never.
 */
private val NEXT_UP_DAYS = listOf(0, 7, 14, 30, 60, 90, 180, 365)

/**
 * The look of the home screen. It also sets the theme of the other screens: Ember, Lumina and Nocturne each have
 * one. The legacy Classic keeps a theme that isn't one of theirs, and otherwise goes back to its own default theme.
 */
internal fun SettingsStores.lookBinding() = SettingBinding(
	keys = setOf(UserPreferences.homeStyle.key, UserPreferences.appTheme.key),
	get = { user[UserPreferences.homeStyle] },
	set = { style: HomeStyle ->
		user[UserPreferences.homeStyle] = style
		val theme = AppTheme.entries.firstOrNull { it.homeStyle == style }
		when {
			theme != null -> user[UserPreferences.appTheme] = theme
			user[UserPreferences.appTheme].homeStyle != null -> user[UserPreferences.appTheme] = AppTheme.LEGACY_DEFAULT
		}
	},
)

/**
 * The genre rows the looks show, by the name their rows have, in the order they show. Collections and Music are
 * rows of the Classic home only.
 */
internal fun SettingsStores.lookGenres() = listOf(
	"Sci-Fi & Fantasy" to userSettings.showSciFiRow,
	"Comedy" to userSettings.showComedyRow,
	"Romance" to userSettings.showRomanceRow,
	"Animation" to userSettings.showAnimationRow,
	"Action" to userSettings.showActionRow,
	"Action & Adventure" to userSettings.showActionAdventureRow,
	"Documentary" to userSettings.showDocumentaryRow,
	"Reality" to userSettings.showRealityRow,
	"Family" to userSettings.showFamilyRow,
	"Horror" to userSettings.showHorrorRow,
	"Fantasy" to userSettings.showFantasyRow,
	"History" to userSettings.showHistoryRow,
	"Mystery" to userSettings.showMysteryRow,
	"Thriller" to userSettings.showThrillerRow,
	"War" to userSettings.showWarRow,
)

/**
 * The page of a category, titled with its name.
 */
internal fun categoryPage(category: SettingsCategory, body: SettingsPageBuilder.() -> Unit) =
	settingsPage(category.id, res(category.title), body = body)
