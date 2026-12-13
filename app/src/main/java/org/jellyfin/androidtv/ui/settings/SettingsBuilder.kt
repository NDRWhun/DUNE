package org.jellyfin.androidtv.ui.settings

import androidx.annotation.StringRes
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.AppLanguage
import org.jellyfin.preference.Preference
import org.jellyfin.preference.PreferenceEnum
import org.jellyfin.preference.store.PreferenceStore
import java.util.UUID

/**
 * Reads and writes one setting. [keys] are the preference keys it changes, which the tests compare with the old
 * settings screens. [id] identifies the item on its page.
 */
internal class SettingBinding<T>(
	val keys: Set<String>,
	val get: () -> T,
	val set: (T) -> Unit,
	val id: String = keys.first(),
)

/**
 * Binds a preference that is not an enum, like a toggle or a number.
 */
internal fun <T : Any> PreferenceStore<*, *>.bindValue(preference: Preference<T>) = SettingBinding(
	keys = setOf(preference.key),
	get = { this[preference] },
	set = { value: T -> this[preference] = value },
)

/**
 * Binds an enum preference. Enums need their own function: the store reads them with a getter of their own.
 */
internal fun <T : Enum<T>> PreferenceStore<*, *>.bindEnum(preference: Preference<T>) = SettingBinding(
	keys = setOf(preference.key),
	get = { this[preference] },
	set = { value: T -> this[preference] = value },
)

/**
 * Changes how a binding stores its value, for example a number kept as text.
 */
internal fun <T, R> SettingBinding<T>.map(id: String = this.id, read: (T) -> R, write: (R) -> T) = SettingBinding(
	keys = keys,
	get = { read(get()) },
	set = { value: R -> set(write(value)) },
	id = id,
)

/**
 * Something the settings do outside their own preferences. The view model runs the commands it can, and hands the
 * others (opening screens, restarting) to the activity.
 */
internal sealed interface SettingsCommand {
	data object ChangeAvatar : SettingsCommand
	data object SwitchUser : SettingsCommand
	data object SignOut : SettingsCommand
	data object Restart : SettingsCommand
	data class ChangeLanguage(val language: AppLanguage) : SettingsCommand
	data object CheckForUpdates : SettingsCommand
	data object OpenLicenses : SettingsCommand
	data object ReportDeviceProfile : SettingsCommand
	data object ClearImageCache : SettingsCommand
	data class RemoveServer(val serverId: UUID) : SettingsCommand
	data class SignOutAccount(val serverId: UUID, val userId: UUID) : SettingsCommand
	data class RemoveAccount(val serverId: UUID, val userId: UUID) : SettingsCommand
}

/**
 * A page opened from a category.
 */
internal sealed interface SettingsRoute {
	data class Library(val id: UUID) : SettingsRoute
	data object LiveTvGuide : SettingsRoute
	data class Server(val id: UUID) : SettingsRoute
	data class Account(val serverId: UUID, val userId: UUID) : SettingsRoute
}

/**
 * What happens after an option is picked: nothing more, or a question with a command to run on Yes.
 */
internal sealed interface SettingOutcome {
	data object Done : SettingOutcome
	data class Ask(val confirmation: SettingsConfirmation, val command: SettingsCommand) : SettingOutcome
}

/**
 * What an item does when it is used.
 */
internal sealed interface SettingHandler {
	/**
	 * The preference keys the item changes.
	 */
	val keys: Set<String>

	class Toggle(val binding: SettingBinding<Boolean>) : SettingHandler {
		override val keys get() = binding.keys
	}

	class Choice(override val keys: Set<String>, val pick: (optionId: String) -> SettingOutcome) : SettingHandler

	class MultiChoice(val bindings: Map<String, SettingBinding<Boolean>>) : SettingHandler {
		override val keys get() = bindings.values.flatMap { it.keys }.toSet()
	}

	class Slider(val binding: SettingBinding<Int>) : SettingHandler {
		override val keys get() = binding.keys
	}

	class Key(val binding: SettingBinding<Int>) : SettingHandler {
		override val keys get() = binding.keys
	}

	class Action(val command: SettingsCommand, val confirmation: SettingsConfirmation?) : SettingHandler {
		override val keys get() = emptySet<String>()
	}

	class Link(val route: SettingsRoute) : SettingHandler {
		override val keys get() = emptySet<String>()
	}
}

/**
 * A built page with what its items do, by item id.
 */
internal class SettingsBuild(
	val page: SettingsPage,
	val handlers: Map<String, SettingHandler>,
)

/**
 * An option of a choice before it is built: the [value] it stands for and how it shows.
 */
internal data class ChoiceOption<T>(
	val value: T,
	val label: SettingText,
	val summary: SettingText? = null,
	val swatch: Long? = null,
)

/**
 * An option of a choice with several picks, each a setting that is on or off.
 */
internal data class MultiOption(
	val binding: SettingBinding<Boolean>,
	val label: SettingText,
)

/**
 * A string resource as a setting text.
 */
internal fun res(@StringRes id: Int, vararg args: Any) = SettingText.Res(id, args.toList())

/**
 * Untranslated text, like a name.
 */
internal fun raw(text: String) = SettingText.Raw(text)

/**
 * The options of an enum, labelled with their names. [except] leaves out entries that do nothing.
 */
internal fun <T> enumOptions(entries: List<T>, except: Set<T> = emptySet()): List<ChoiceOption<T>>
	where T : Enum<T>, T : PreferenceEnum = entries
	.filter { !it.hidden && it !in except }
	.map { ChoiceOption(it, res(it.nameRes)) }

/**
 * Builds a page from sections.
 */
internal fun settingsPage(
	id: String,
	title: SettingText,
	loading: Boolean = false,
	body: SettingsPageBuilder.() -> Unit,
): SettingsBuild {
	val builder = SettingsPageBuilder()
	if (!loading) builder.body()
	return SettingsBuild(SettingsPage(id, title, builder.sections.toList(), loading), builder.handlers.toMap())
}

/**
 * Collects the sections of a page.
 */
@SettingsDsl
internal class SettingsPageBuilder {
	val sections = mutableListOf<SettingsSection>()
	val handlers = mutableMapOf<String, SettingHandler>()

	/**
	 * Adds a section. A section without items is left out.
	 */
	fun section(title: SettingText? = null, note: SettingText? = null, body: SettingsSectionBuilder.() -> Unit) {
		val builder = SettingsSectionBuilder(handlers)
		builder.body()
		if (builder.items.isNotEmpty()) sections.add(SettingsSection(builder.items.toList(), title, note))
	}
}

/**
 * Marks the builders of the settings, so a section can't add to the page around it by mistake.
 */
@DslMarker
internal annotation class SettingsDsl

/**
 * Collects the items of a section, with what they do.
 */
@SettingsDsl
@Suppress("LongParameterList")
internal class SettingsSectionBuilder(private val handlers: MutableMap<String, SettingHandler>) {
	val items = mutableListOf<SettingItem>()

	/**
	 * Adds an item, and what it does if it does something.
	 */
	fun add(item: SettingItem, handler: SettingHandler? = null) {
		require(handlers.keys.none { it == item.id } && items.none { it.id == item.id }) { "Duplicate item ${item.id}" }
		items.add(item)
		if (handler != null) handlers[item.id] = handler
	}

	/**
	 * A setting that is on or off. [summaryOff] shows instead of [summary] while it is off.
	 */
	fun toggle(
		binding: SettingBinding<Boolean>,
		title: SettingText,
		summary: SettingText? = null,
		summaryOff: SettingText? = summary,
		enabled: Boolean = true,
	) {
		val checked = binding.get()
		add(
			SettingItem.Toggle(binding.id, title, checked, if (checked) summary else summaryOff, enabled),
			SettingHandler.Toggle(binding),
		)
	}

	/**
	 * One of a list of options. [pick] replaces the plain write, for options that ask before they apply.
	 */
	fun <T> choice(
		binding: SettingBinding<T>,
		title: SettingText,
		options: List<ChoiceOption<T>>,
		summary: SettingText? = null,
		enabled: Boolean = true,
		pick: ((T) -> SettingOutcome)? = null,
	) {
		val current = binding.get()
		val built = options.mapIndexed { index, option ->
			SettingOption(index.toString(), option.label, option.value == current, option.summary, option.swatch)
		}
		val value = options.firstOrNull { it.value == current }?.label ?: res(R.string.not_set)
		add(
			SettingItem.Choice(binding.id, title, value, built, multiple = false, summary = summary, enabled = enabled),
			SettingHandler.Choice(binding.keys) { optionId ->
				val option = options.getOrNull(optionId.toIntOrNull() ?: -1)
				when {
					option == null -> SettingOutcome.Done
					pick != null -> pick(option.value)
					else -> {
						binding.set(option.value)
						SettingOutcome.Done
					}
				}
			},
		)
	}

	/**
	 * Several options that are each on or off, like the genre rows.
	 */
	fun multiChoice(id: String, title: SettingText, options: List<MultiOption>, summary: SettingText? = null) {
		val built = options.map { option -> SettingOption(option.binding.id, option.label, option.binding.get()) }
		val chosen = built.filter { it.selected }.map { it.label }
		val value = if (chosen.isEmpty()) res(R.string.lbl_none) else SettingText.Joined(chosen)
		add(
			SettingItem.Choice(id, title, value, built, multiple = true, summary = summary),
			SettingHandler.MultiChoice(options.associate { it.binding.id to it.binding }),
		)
	}

	/**
	 * A number changed in steps. [format] describes a position, like "7 s".
	 */
	fun slider(
		binding: SettingBinding<Int>,
		title: SettingText,
		range: IntProgression,
		format: (Int) -> SettingText,
		summary: SettingText? = null,
		enabled: Boolean = true,
	) {
		val position = binding.get()
		add(
			SettingItem.Slider(binding.id, title, position, range.first, range.last, range.step, format(position), summary, enabled),
			SettingHandler.Slider(binding),
		)
	}

	/**
	 * A button of the remote, assigned by pressing it.
	 */
	fun key(binding: SettingBinding<Int>, title: SettingText, defaultKeyCode: Int) {
		add(SettingItem.KeyCapture(binding.id, title, binding.get(), defaultKeyCode), SettingHandler.Key(binding))
	}

	/**
	 * Something to do. With a [confirmation] it asks first.
	 */
	fun action(
		id: String,
		title: SettingText,
		command: SettingsCommand,
		summary: SettingText? = null,
		confirmation: SettingsConfirmation? = null,
		enabled: Boolean = true,
	) {
		add(
			SettingItem.Action(id, title, summary, destructive = confirmation != null, enabled = enabled),
			SettingHandler.Action(command, confirmation),
		)
	}

	/**
	 * Opens a page of its own.
	 */
	fun link(id: String, title: SettingText, route: SettingsRoute, summary: SettingText? = null, enabled: Boolean = true) {
		add(SettingItem.Link(id, title, summary, enabled), SettingHandler.Link(route))
	}

	/**
	 * Information that can't be changed.
	 */
	fun info(id: String, title: SettingText, value: SettingText) {
		add(SettingItem.Info(id, title, value))
	}
}
