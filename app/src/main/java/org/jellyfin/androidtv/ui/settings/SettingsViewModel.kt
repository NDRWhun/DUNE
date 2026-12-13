package org.jellyfin.androidtv.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.LibraryPreferences
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import timber.log.Timber
import java.util.UUID

/**
 * Something the settings ask their activity to do.
 */
internal sealed interface SettingsEvent {
	data object Close : SettingsEvent
	data object ChangeAvatar : SettingsEvent
	data object SwitchUser : SettingsEvent
	data object Restart : SettingsEvent
	data object CheckForUpdates : SettingsEvent
	data object OpenLicenses : SettingsEvent
	data class Message(val text: SettingText) : SettingsEvent
}

/**
 * The settings of the home looks. It builds the shown pages again after every change, keeps track of the page
 * opened from a category and of what shows over it, and runs the commands of the items.
 */
@Suppress("TooManyFunctions")
internal class SettingsViewModel(
	private val stores: SettingsStores,
	private val session: SettingsSession,
	private val system: SettingsSystem,
) : ViewModel(), SettingsActions {
	/**
	 * What shows over the items: the options, slider or key capture of an item, or a question.
	 */
	private sealed interface Open {
		data class Item(val id: String) : Open
		data class Question(val confirmation: SettingsConfirmation, val command: SettingsCommand) : Open
	}

	private val definitions = SettingsDefinitions(stores)

	private val _state = MutableStateFlow<SettingsUiState?>(null)
	val state: StateFlow<SettingsUiState?> = _state.asStateFlow()

	private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
	val events: Flow<SettingsEvent> = _events.receiveAsFlow()

	private var openedWith = HomeStyle.EMBER
	private var data = SettingsData(device = system.device())
	private var category: SettingsCategory? = null
	private val routes = mutableListOf<SettingsRoute>()
	private var library: LibraryPreferences? = null
	private var liveTvLoaded = false
	private var open: Open? = null
	private var handlers: Map<String, SettingHandler> = emptyMap()
	private var started = false
	private var reporting = false

	/**
	 * Shows the settings in [look], the look they were opened from. Only the first call counts.
	 */
	fun start(look: HomeStyle) {
		if (started) return
		started = true
		openedWith = look
		data = data.copy(
			user = session.currentUser(),
			serverName = session.currentServerName(),
			imageCacheBytes = system.imageCacheBytes(),
			bitrates = system.bitrates(),
		)
		refresh()
		viewModelScope.launch { load() }
	}

	/**
	 * Saves the settings kept on the server, for example when the app goes to the background.
	 */
	fun save() {
		library?.let(system::saveInBackground)
		if (liveTvLoaded) system.saveInBackground(stores.liveTv)
	}

	override fun showCategory(category: SettingsCategory) {
		if (category == this.category) return
		closeRoutes()
		this.category = category
		refresh()
	}

	override fun activate(item: SettingItem) {
		if (!item.enabled) return
		when (val handler = handlers[item.id]) {
			is SettingHandler.Toggle -> {
				handler.binding.set(!handler.binding.get())
				refresh()
			}

			is SettingHandler.Choice, is SettingHandler.MultiChoice, is SettingHandler.Slider, is SettingHandler.Key -> {
				open = Open.Item(item.id)
				refresh()
			}

			is SettingHandler.Action -> {
				val confirmation = handler.confirmation
				if (confirmation != null) ask(confirmation, handler.command) else run(handler.command)
			}

			is SettingHandler.Link -> openRoute(handler.route)
			null -> Unit
		}
	}

	override fun choose(option: SettingOption) {
		when (val handler = openHandler()) {
			is SettingHandler.Choice -> {
				// One pick closes the options
				open = null
				when (val outcome = handler.pick(option.id)) {
					SettingOutcome.Done -> refresh()
					is SettingOutcome.Ask -> ask(outcome.confirmation, outcome.command)
				}
			}

			is SettingHandler.MultiChoice -> {
				// Several can be picked, the options stay until Back
				handler.bindings[option.id]?.let { it.set(!it.get()) }
				refresh()
			}

			else -> Unit
		}
	}

	override fun slide(position: Int) {
		val handler = openHandler() as? SettingHandler.Slider ?: return
		val item = openItem() as? SettingItem.Slider ?: return
		handler.binding.set(snapSlider(position, item.min, item.max, item.step))
		refresh()
	}

	override fun captureKey(keyCode: Int) {
		if (!isAssignableKey(keyCode)) return
		val handler = openHandler() as? SettingHandler.Key ?: return
		handler.binding.set(keyCode)
		open = null
		refresh()
	}

	override fun resetKey() {
		val handler = openHandler() as? SettingHandler.Key ?: return
		val item = openItem() as? SettingItem.KeyCapture ?: return
		handler.binding.set(item.defaultKeyCode)
		open = null
		refresh()
	}

	override fun confirm() {
		val question = open as? Open.Question ?: return
		open = null
		refresh()
		run(question.command)
	}

	override fun dismiss() {
		if (open == null) return
		open = null
		refresh()
	}

	override fun back() {
		when {
			open != null -> dismiss()
			routes.isNotEmpty() -> {
				closeRoute()
				refresh()
			}

			else -> {
				closeRoutes()
				send(SettingsEvent.Close)
			}
		}
	}

	/**
	 * Loads the servers with their accounts, and the libraries of the signed-in user.
	 */
	private suspend fun load() {
		val servers = loadOrNull("servers") { session.servers() }.orEmpty()
		val libraries = if (data.signedIn) loadOrNull("libraries") { system.libraries() }.orEmpty() else emptyList()
		data = data.copy(servers = servers, libraries = libraries, serverName = session.currentServerName())
		refresh()
	}

	private suspend fun reloadServers() {
		data = data.copy(servers = loadOrNull("servers") { session.servers() }.orEmpty())
		refresh()
	}

	/**
	 * Builds the shown pages again, and what shows over them.
	 */
	private fun refresh() {
		val categories = definitions.categories(data)
		val current = category?.takeIf { it in categories } ?: categories.first()
		category = current
		val page = definitions.page(current, data)

		// A page whose server or account was removed closes
		var subPage: SettingsBuild? = null
		while (routes.isNotEmpty() && subPage == null) {
			subPage = definitions.subPage(routes.last(), data, library, liveTvLoaded)
			if (subPage == null) closeRoute()
		}

		val shown = subPage ?: page
		handlers = shown.handlers
		_state.value = SettingsUiState(
			look = shownLook(),
			categories = categories,
			category = current,
			page = page.page,
			subPage = subPage?.page,
			overlay = overlay(shown.page),
		)
	}

	/**
	 * The look the settings show in: the chosen one, or the one they were opened from while Classic is chosen.
	 */
	private fun shownLook(): HomeStyle {
		val chosen = stores.user[UserPreferences.homeStyle]
		return if (chosen == HomeStyle.CLASSIC) openedWith else chosen
	}

	private fun overlay(page: SettingsPage): SettingsOverlay? = when (val current = open) {
		is Open.Question -> SettingsOverlay.Confirm(current.confirmation)
		is Open.Item -> when (val item = page.items.firstOrNull { it.id == current.id }?.takeIf { it.enabled }) {
			is SettingItem.Choice -> SettingsOverlay.Options(item)
			is SettingItem.Slider -> SettingsOverlay.Slider(item)
			is SettingItem.KeyCapture -> SettingsOverlay.KeyCapture(item)
			else -> {
				// The item is gone or can't be changed any more
				open = null
				null
			}
		}

		null -> null
	}

	private fun openHandler(): SettingHandler? = (open as? Open.Item)?.let { handlers[it.id] }

	private fun openItem(): SettingItem? {
		val id = (open as? Open.Item)?.id ?: return null
		return _state.value?.shownPage?.items?.firstOrNull { it.id == id }
	}

	private fun ask(confirmation: SettingsConfirmation, command: SettingsCommand) {
		open = Open.Question(confirmation, command)
		refresh()
	}

	private fun openRoute(route: SettingsRoute) {
		routes.add(route)
		open = null
		when (route) {
			is SettingsRoute.Library -> loadLibrary(route)
			SettingsRoute.LiveTvGuide -> loadLiveTv()
			else -> Unit
		}
		refresh()
	}

	private fun loadLibrary(route: SettingsRoute.Library) {
		library = null
		val id = data.libraries.firstOrNull { it.id == route.id }?.displayPreferencesId ?: return
		viewModelScope.launch {
			val store = loadOrNull("library settings") { system.libraryPreferences(id) }
			if (routes.lastOrNull() != route) return@launch
			if (store == null) {
				closeRoute()
				send(SettingsEvent.Message(res(R.string.look_settings_load_error)))
			}
			library = store
			refresh()
		}
	}

	private fun loadLiveTv() {
		liveTvLoaded = false
		viewModelScope.launch {
			loadOrNull("guide options") { stores.liveTv.update() }
			if (routes.lastOrNull() != SettingsRoute.LiveTvGuide) return@launch
			liveTvLoaded = true
			refresh()
		}
	}

	/**
	 * Closes the page opened last, and saves its settings if they are kept on the server.
	 */
	private fun closeRoute() {
		when (routes.removeLastOrNull()) {
			is SettingsRoute.Library -> library?.let(system::saveInBackground)
			SettingsRoute.LiveTvGuide -> if (liveTvLoaded) system.saveInBackground(stores.liveTv)
			else -> Unit
		}
		if (routes.none { it is SettingsRoute.Library }) library = null
		if (SettingsRoute.LiveTvGuide !in routes) liveTvLoaded = false
		open = null
	}

	private fun closeRoutes() {
		while (routes.isNotEmpty()) closeRoute()
		open = null
	}

	private fun send(event: SettingsEvent) {
		_events.trySend(event)
	}

	@Suppress("CyclomaticComplexMethod")
	private fun run(command: SettingsCommand) {
		when (command) {
			SettingsCommand.ChangeAvatar -> send(SettingsEvent.ChangeAvatar)
			SettingsCommand.SwitchUser -> send(SettingsEvent.SwitchUser)
			SettingsCommand.SignOut -> {
				session.signOutCurrent()
				send(SettingsEvent.SwitchUser)
			}

			SettingsCommand.Restart -> send(SettingsEvent.Restart)
			is SettingsCommand.ChangeLanguage -> {
				system.saveLanguage(command.language)
				send(SettingsEvent.Restart)
			}

			SettingsCommand.CheckForUpdates -> send(SettingsEvent.CheckForUpdates)
			SettingsCommand.OpenLicenses -> send(SettingsEvent.OpenLicenses)
			SettingsCommand.ReportDeviceProfile -> reportDeviceProfile()
			SettingsCommand.ClearImageCache -> {
				system.clearImageCache()
				data = data.copy(imageCacheBytes = system.imageCacheBytes())
				refresh()
			}

			is SettingsCommand.RemoveServer -> removeServer(command.serverId)
			is SettingsCommand.SignOutAccount -> signOutAccount(command.serverId, command.userId)
			is SettingsCommand.RemoveAccount -> removeAccount(command.serverId, command.userId)
		}
	}

	private fun removeServer(serverId: UUID) {
		val current = session.isCurrent(serverId)
		viewModelScope.launch {
			loadOrNull("server removal") { session.removeServer(serverId) }
			if (current) send(SettingsEvent.SwitchUser) else reloadServers()
		}
	}

	private fun signOutAccount(serverId: UUID, userId: UUID) {
		session.signOut(serverId, userId)
		if (session.isCurrent(serverId, userId)) send(SettingsEvent.SwitchUser) else viewModelScope.launch { reloadServers() }
	}

	private fun removeAccount(serverId: UUID, userId: UUID) {
		val current = session.isCurrent(serverId, userId)
		session.removeAccount(serverId, userId)
		if (current) send(SettingsEvent.SwitchUser) else viewModelScope.launch { reloadServers() }
	}

	/**
	 * Uploads what the device can play. The item stays off after it worked, like in the old settings.
	 */
	private fun reportDeviceProfile() {
		if (reporting) return
		reporting = true
		data = data.copy(deviceProfileReported = true)
		refresh()
		viewModelScope.launch {
			val fileName = loadOrNull("device profile report") { system.reportDeviceProfile() }
			reporting = false
			if (fileName == null) {
				data = data.copy(deviceProfileReported = false)
				refresh()
				send(SettingsEvent.Message(res(R.string.pref_report_device_profile_failure)))
			} else {
				send(SettingsEvent.Message(res(R.string.pref_report_device_profile_success, fileName)))
			}
		}
	}

	/**
	 * Runs [action], or logs why it failed and returns null.
	 */
	private suspend fun <T> loadOrNull(what: String, action: suspend () -> T): T? = try {
		action()
	} catch (err: CancellationException) {
		throw err
	} catch (@Suppress("TooGenericExceptionCaught") err: Exception) {
		Timber.w(err, "Unable to load the %s", what)
		null
	}
}
