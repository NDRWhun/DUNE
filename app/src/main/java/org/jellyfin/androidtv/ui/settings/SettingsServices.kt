package org.jellyfin.androidtv.ui.settings

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.auth.model.PrivateUser
import org.jellyfin.androidtv.auth.repository.AuthenticationRepository
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.auth.repository.ServerUserRepository
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.constant.getQualityProfiles
import org.jellyfin.androidtv.data.repository.UserViewsRepository
import org.jellyfin.androidtv.preference.LibraryPreferences
import org.jellyfin.androidtv.preference.PreferencesRepository
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.AppLanguage
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.home.looks.shared.toLookUser
import org.jellyfin.androidtv.util.isTvDevice
import org.jellyfin.androidtv.util.profile.createDeviceProfileReport
import org.jellyfin.preference.store.AsyncPreferenceStore
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.systemApi
import org.jellyfin.sdk.model.api.CollectionType
import java.util.UUID

/**
 * The signed-in user, and the servers and accounts saved on this device.
 */
internal class SettingsSession(
	private val sessionRepository: SessionRepository,
	private val userRepository: UserRepository,
	private val serverRepository: ServerRepository,
	private val serverUserRepository: ServerUserRepository,
	private val authenticationRepository: AuthenticationRepository,
) {
	/**
	 * The signed-in user, or null when nobody is.
	 */
	fun currentUser(): LookUser? =
		if (sessionRepository.currentSession.value == null) null else userRepository.currentUser.value?.toLookUser()

	/**
	 * The name of the server of the signed-in user.
	 */
	fun currentServerName(): String? {
		val serverId = sessionRepository.currentSession.value?.serverId ?: return null
		return serverRepository.storedServers.value.firstOrNull { it.id == serverId }?.name
	}

	/**
	 * True when [userId] on [serverId] is signed in, or any user of [serverId] when [userId] is null.
	 */
	fun isCurrent(serverId: UUID, userId: UUID? = null): Boolean {
		val session = sessionRepository.currentSession.value ?: return false
		return session.serverId == serverId && (userId == null || session.userId == userId)
	}

	/**
	 * The saved servers with their accounts.
	 */
	suspend fun servers(): List<SettingsServer> {
		serverRepository.loadStoredServers()
		return serverRepository.storedServers.value.map { server ->
			SettingsServer(
				id = server.id,
				name = server.name,
				address = server.address,
				accounts = serverUserRepository.getStoredServerUsers(server).map { user ->
					SettingsAccount(
						id = user.id,
						serverId = user.serverId,
						name = user.name,
						lastUsed = user.lastUsed,
						signedIn = user.accessToken != null,
						current = isCurrent(user.serverId, user.id),
					)
				},
			)
		}
	}

	/**
	 * Signs out [userId] on this device: the password is needed to sign in again.
	 */
	fun signOut(serverId: UUID, userId: UUID): Boolean {
		val user = storedUser(serverId, userId) ?: return false
		return authenticationRepository.logout(user)
	}

	/**
	 * Signs out the signed-in user on this device.
	 */
	fun signOutCurrent(): Boolean {
		val session = sessionRepository.currentSession.value ?: return false
		return signOut(session.serverId, session.userId)
	}

	/**
	 * Removes [userId] from this device.
	 */
	fun removeAccount(serverId: UUID, userId: UUID) {
		storedUser(serverId, userId)?.let(serverUserRepository::deleteStoredUser)
	}

	/**
	 * Removes [serverId] and its accounts from this device.
	 */
	suspend fun removeServer(serverId: UUID): Boolean = serverRepository.deleteServer(serverId)

	private fun storedUser(serverId: UUID, userId: UUID): PrivateUser? {
		val server = serverRepository.storedServers.value.firstOrNull { it.id == serverId } ?: return null
		return serverUserRepository.getStoredServerUsers(server).firstOrNull { it.id == userId }
	}
}

/**
 * The app and the device: libraries, the image cache, the language, and reports to the server.
 */
internal class SettingsSystem(
	private val context: Context,
	private val api: ApiClient,
	private val imageLoader: ImageLoader,
	private val userViewsRepository: UserViewsRepository,
	private val preferencesRepository: PreferencesRepository,
	private val userPreferences: UserPreferences,
) {
	private companion object {
		/**
		 * The file LocaleUtils reads the language from when the app starts.
		 */
		private const val LANGUAGE_FILE = "org.jellyfin.androidtv.preferences"
		private const val LANGUAGE_KEY = "app_language"
	}

	fun device() = SettingsDevice(
		version = BuildConfig.VERSION_NAME,
		model = "${Build.MANUFACTURER} ${Build.MODEL}",
		tv = context.isTvDevice(),
		sdk = Build.VERSION.SDK_INT,
	)

	/**
	 * The keys of the streaming qualities, best first.
	 */
	fun bitrates() = getQualityProfiles(context).keys.toList()

	fun imageCacheBytes(): Long = imageLoader.diskCache?.size ?: 0L

	fun clearImageCache() {
		imageLoader.memoryCache?.clear()
		imageLoader.diskCache?.clear()
	}

	/**
	 * The libraries of the signed-in user.
	 */
	suspend fun libraries(): List<SettingsLibrary> = userViewsRepository.views.first().map { view ->
		SettingsLibrary(
			id = view.id,
			name = view.name.orEmpty(),
			displayPreferencesId = view.displayPreferencesId,
			gridView = userViewsRepository.allowGridView(view.collectionType),
			viewSelection = userViewsRepository.allowViewSelection(view.collectionType),
			liveTv = view.collectionType == CollectionType.LIVETV,
		)
	}

	/**
	 * The display settings of a library, freshly loaded from the server.
	 */
	suspend fun libraryPreferences(displayPreferencesId: String): LibraryPreferences = withContext(Dispatchers.IO) {
		preferencesRepository.getLibraryPreferences(displayPreferencesId).also { it.update() }
	}

	/**
	 * Saves settings kept on the server. It goes on after the settings close.
	 */
	fun saveInBackground(store: AsyncPreferenceStore<*, *>) {
		ProcessLifecycleOwner.get().lifecycleScope.launch { store.commit() }
	}

	/**
	 * Saves the app language for the next start. LocaleUtils reads its code from a file of its own.
	 */
	fun saveLanguage(language: AppLanguage) {
		context.getSharedPreferences(LANGUAGE_FILE, Context.MODE_PRIVATE).edit { putString(LANGUAGE_KEY, language.code) }
		userPreferences[UserPreferences.appLanguage] = language
	}

	/**
	 * Uploads a report of what the device can play, and returns the name the server saved it under.
	 */
	suspend fun reportDeviceProfile(): String = withContext(Dispatchers.IO) {
		api.systemApi.logFile(createDeviceProfileReport(context, userPreferences)).content.fileName
	}
}
