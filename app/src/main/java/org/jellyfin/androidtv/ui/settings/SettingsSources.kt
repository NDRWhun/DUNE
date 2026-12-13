package org.jellyfin.androidtv.ui.settings

import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.preference.LiveTvPreferences
import org.jellyfin.androidtv.preference.SystemPreferences
import org.jellyfin.androidtv.preference.TelemetryPreferences
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.UserSettingPreferences
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentRepository
import java.util.UUID

/**
 * The stores the settings read and write.
 */
internal data class SettingsStores(
	val user: UserPreferences,
	val userSettings: UserSettingPreferences,
	val authentication: AuthenticationPreferences,
	val telemetry: TelemetryPreferences,
	val system: SystemPreferences,
	val liveTv: LiveTvPreferences,
	val segments: MediaSegmentRepository,
)

/**
 * What the settings show besides the preferences: the signed-in user, the libraries, the servers and accounts on
 * this device, and facts about the app and the device. The view model loads it.
 *
 * @param bitrates the keys of the streaming qualities, in megabits per second, best first
 */
internal data class SettingsData(
	val device: SettingsDevice,
	val user: LookUser? = null,
	val serverName: String? = null,
	val libraries: List<SettingsLibrary> = emptyList(),
	val servers: List<SettingsServer> = emptyList(),
	val imageCacheBytes: Long = 0,
	val deviceProfileReported: Boolean = false,
	val bitrates: List<String> = emptyList(),
) {
	/**
	 * Someone is signed in, so the profile and the settings of the account show.
	 */
	val signedIn: Boolean get() = user != null
}

/**
 * The app and the device it runs on.
 *
 * @param tv true on a TV, where the warning about other devices doesn't show
 * @param sdk the Android version, as its API level
 */
internal data class SettingsDevice(
	val version: String,
	val model: String,
	val tv: Boolean,
	val sdk: Int,
)

/**
 * A library of the signed-in user.
 *
 * @param displayPreferencesId where its display settings are kept on the server, or null when it has none
 * @param viewSelection true when it can show the smart screen instead of a grid
 */
internal data class SettingsLibrary(
	val id: UUID,
	val name: String,
	val displayPreferencesId: String?,
	val gridView: Boolean,
	val viewSelection: Boolean,
	val liveTv: Boolean,
)

/**
 * A server saved on this device, with its accounts.
 */
internal data class SettingsServer(
	val id: UUID,
	val name: String,
	val address: String,
	val accounts: List<SettingsAccount>,
)

/**
 * An account saved on this device.
 *
 * @param lastUsed when it was last used, in milliseconds since 1970
 * @param signedIn true while it has a sign-in on this device, so it can sign out
 * @param current true for the signed-in user
 */
internal data class SettingsAccount(
	val id: UUID,
	val serverId: UUID,
	val name: String,
	val lastUsed: Long,
	val signedIn: Boolean,
	val current: Boolean,
)
