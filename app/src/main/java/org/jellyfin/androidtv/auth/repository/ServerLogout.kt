package org.jellyfin.androidtv.auth.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.preference.TelemetryPreferences
import org.jellyfin.androidtv.util.sdk.forUser
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.model.DeviceInfo
import timber.log.Timber
import java.util.UUID

/**
 * Signs a user out on the server, for when the app signs the user out or forgets the user or the server: the server
 * then no longer accepts the user's access token. This happens in the background, and the app forgets the access
 * token whether or not the server could be reached.
 */
class ServerLogout(
	private val jellyfin: Jellyfin,
	private val defaultDeviceInfo: DeviceInfo,
	private val telemetryPreferences: TelemetryPreferences,
) {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	fun logout(address: String, userId: UUID, accessToken: String?) {
		if (accessToken.isNullOrBlank()) return

		// Crash reports are sent with the access token of the last session
		if (telemetryPreferences[TelemetryPreferences.crashReportToken] == accessToken) {
			telemetryPreferences[TelemetryPreferences.crashReportToken] = ""
			telemetryPreferences[TelemetryPreferences.crashReportUrl] = ""
		}

		scope.launch {
			val api = jellyfin.createApi(address, accessToken = accessToken, deviceInfo = defaultDeviceInfo.forUser(userId))

			try {
				api.sessionApi.reportSessionEnded()
				Timber.i("Signed out user $userId on the server")
			} catch (err: ApiClientException) {
				Timber.w(err, "Unable to sign out user $userId on the server")
			}
		}
	}
}
