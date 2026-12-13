package org.jellyfin.androidtv.ui.settings

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser

/**
 * A category of the settings of the home looks, in the order of the list. The ids are fixed: the icons of the looks
 * are named after them (for example `ember_settings_playback`, see [settingsIcon]).
 */
internal enum class SettingsCategory(
	val id: String,
	@StringRes val title: Int,
) {
	PROFILE("profile", R.string.look_settings_profile),
	HOME("home", R.string.lbl_home),
	PLAYBACK("playback", R.string.pref_playback),
	SUBTITLES("subtitles", R.string.pref_subtitles),
	AUDIO("audio", R.string.pref_audio),
	APPEARANCE("appearance", R.string.look_settings_appearance),
	LIBRARIES("libraries", R.string.pref_libraries),
	SCREENSAVER("screensaver", R.string.pref_screensaver),
	ACCOUNT("account", R.string.look_settings_account),
	ADVANCED("advanced", R.string.look_settings_advanced),
	ABOUT("about", R.string.look_settings_about),
}

/**
 * A text of the settings. It is resolved where it shows (see [resolve]), so the pages don't need a context and
 * the tests can read them.
 */
@Immutable
internal sealed interface SettingText {
	/**
	 * A string resource. Arguments that are texts themselves are resolved first.
	 */
	data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : SettingText

	/**
	 * A plural resource for [count]. The plurals of the settings take the number as their first argument.
	 */
	data class Plural(@PluralsRes val id: Int, val count: Int, val number: Any = count) : SettingText

	/**
	 * Text that isn't translated: a name, a version, a language in its own language.
	 */
	data class Raw(val text: String) : SettingText

	/**
	 * A size in bytes, like "12 MB".
	 */
	data class FileSize(val bytes: Long) : SettingText

	/**
	 * Several texts after each other, separated by a comma.
	 */
	data class Joined(val parts: List<SettingText>) : SettingText
}

/**
 * One setting, or something to do, on a page. The [id] is unique on its page; for a setting of its own it is the
 * key of its preference.
 */
@Immutable
internal sealed interface SettingItem {
	val id: String
	val title: SettingText
	val enabled: Boolean

	/**
	 * A setting that is on or off.
	 */
	data class Toggle(
		override val id: String,
		override val title: SettingText,
		val checked: Boolean,
		val summary: SettingText? = null,
		override val enabled: Boolean = true,
	) : SettingItem

	/**
	 * One of a list of [options], or several of them when [multiple]. [value] describes what is chosen.
	 */
	data class Choice(
		override val id: String,
		override val title: SettingText,
		val value: SettingText,
		val options: List<SettingOption>,
		val multiple: Boolean = false,
		val summary: SettingText? = null,
		override val enabled: Boolean = true,
	) : SettingItem

	/**
	 * A number changed with Left and Right, in [step]s from [min] to [max]. [value] describes the current [position].
	 */
	data class Slider(
		override val id: String,
		override val title: SettingText,
		val position: Int,
		val min: Int,
		val max: Int,
		val step: Int,
		val value: SettingText,
		val summary: SettingText? = null,
		override val enabled: Boolean = true,
	) : SettingItem

	/**
	 * A button of the remote that does something during playback, like picking the audio track.
	 */
	data class KeyCapture(
		override val id: String,
		override val title: SettingText,
		val keyCode: Int,
		val defaultKeyCode: Int,
		override val enabled: Boolean = true,
	) : SettingItem

	/**
	 * Something to do: open another screen, sign out, clear a cache. A [destructive] one asks first.
	 */
	data class Action(
		override val id: String,
		override val title: SettingText,
		val summary: SettingText? = null,
		val destructive: Boolean = false,
		override val enabled: Boolean = true,
	) : SettingItem

	/**
	 * Opens a page of its own, like the display of one library.
	 */
	data class Link(
		override val id: String,
		override val title: SettingText,
		val summary: SettingText? = null,
		override val enabled: Boolean = true,
	) : SettingItem

	/**
	 * Information that can't be changed, like the version.
	 */
	data class Info(
		override val id: String,
		override val title: SettingText,
		val value: SettingText,
	) : SettingItem {
		override val enabled get() = true
	}

	/**
	 * A sample subtitle drawn with the current subtitle settings. It stays in view while the subtitle settings
	 * scroll under it.
	 */
	data class SubtitlePreview(
		override val id: String,
		override val title: SettingText,
		val style: SubtitleStyle,
	) : SettingItem {
		override val enabled get() = true
	}

	/**
	 * The signed-in user, at the top of the profile: the avatar and the name, with the server under it.
	 */
	data class Profile(
		override val id: String,
		override val title: SettingText,
		val user: LookUser?,
		val server: SettingText?,
	) : SettingItem {
		override val enabled get() = true
	}
}

/**
 * An option of a [SettingItem.Choice]. A colour option has a [swatch] (ARGB, like the subtitle colours).
 */
@Immutable
internal data class SettingOption(
	val id: String,
	val label: SettingText,
	val selected: Boolean,
	val summary: SettingText? = null,
	val swatch: Long? = null,
)

/**
 * The subtitle settings, as the player uses them. The colours are ARGB.
 */
@Immutable
internal data class SubtitleStyle(
	val textColor: Long,
	val backgroundColor: Long,
	val strokeColor: Long,
	val size: Float,
	val bold: Boolean,
)

/**
 * A group of items on a page, with an optional [title] above it and a [note] under it.
 */
@Immutable
internal data class SettingsSection(
	val items: List<SettingItem>,
	val title: SettingText? = null,
	val note: SettingText? = null,
)

/**
 * The items of a category, or of a page opened from it (a library, a server). A page that is still [loading] its
 * values from the server has no sections yet.
 */
@Immutable
internal data class SettingsPage(
	val id: String,
	val title: SettingText,
	val sections: List<SettingsSection>,
	val loading: Boolean = false,
) {
	val items: List<SettingItem> get() = sections.flatMap { it.items }
}

/**
 * A question before something that can't be undone, or that restarts the app. The renderers focus [cancel] first.
 */
@Immutable
internal data class SettingsConfirmation(
	val question: SettingText,
	val confirm: SettingText,
	val cancel: SettingText,
	val message: SettingText? = null,
)

/**
 * What shows over the items of a page.
 */
@Immutable
internal sealed interface SettingsOverlay {
	/**
	 * The options of a choice, in place of the items. OK picks one; Back returns to the items.
	 */
	data class Options(val item: SettingItem.Choice) : SettingsOverlay

	/**
	 * A slider in place of the items: Left and Right change it right away, OK and Back return to the items.
	 */
	data class Slider(val item: SettingItem.Slider) : SettingsOverlay

	/**
	 * Waits for a button of the remote to assign it.
	 */
	data class KeyCapture(val item: SettingItem.KeyCapture) : SettingsOverlay

	/**
	 * A question over the whole screen.
	 */
	data class Confirm(val confirmation: SettingsConfirmation) : SettingsOverlay
}

/**
 * Everything a renderer of the settings shows. [page] is the category's page, [subPage] the page opened from it, if
 * any, which shows in its place.
 *
 * @param look the look to show the settings in: the chosen one, or the one they were opened from while Classic is
 * chosen
 */
@Immutable
internal data class SettingsUiState(
	val look: HomeStyle,
	val categories: List<SettingsCategory>,
	val category: SettingsCategory,
	val page: SettingsPage,
	val subPage: SettingsPage? = null,
	val overlay: SettingsOverlay? = null,
) {
	/**
	 * The page whose items show.
	 */
	val shownPage: SettingsPage get() = subPage ?: page
}

/**
 * What the renderers of the settings can do. The state changes in answer, and the renderer shows it.
 */
internal interface SettingsActions {
	/**
	 * Shows a category: focus moved onto it in the list.
	 */
	fun showCategory(category: SettingsCategory)

	/**
	 * OK on an item: a toggle flips, a choice shows its options, a link opens its page, an action runs or asks first.
	 */
	fun activate(item: SettingItem)

	/**
	 * OK on an option of the open choice: it is picked, or turned on or off when several can be picked.
	 */
	fun choose(option: SettingOption)

	/**
	 * Moves the open slider to [position].
	 */
	fun slide(position: Int)

	/**
	 * Assigns a button of the remote to the open key capture.
	 */
	fun captureKey(keyCode: Int)

	/**
	 * Gives the open key capture its default button back.
	 */
	fun resetKey()

	/**
	 * Yes to the open question.
	 */
	fun confirm()

	/**
	 * Closes what shows over the items, or says no to the open question.
	 */
	fun dismiss()

	/**
	 * Back: closes what shows over the items, then the page opened from the category, then the settings.
	 */
	fun back()
}

/**
 * Actions that do nothing, for screenshot tests and previews.
 */
internal object NoSettingsActions : SettingsActions {
	override fun showCategory(category: SettingsCategory) = Unit
	override fun activate(item: SettingItem) = Unit
	override fun choose(option: SettingOption) = Unit
	override fun slide(position: Int) = Unit
	override fun captureKey(keyCode: Int) = Unit
	override fun resetKey() = Unit
	override fun confirm() = Unit
	override fun dismiss() = Unit
	override fun back() = Unit
}
