package org.jellyfin.androidtv.util.apiclient

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.util.AuthorizationHeaderBuilder
import java.util.UUID

/**
 * Requests of the subtitle search and download popup (SubtitleManagementPopup). The address comes from the SDK, and
 * the request signs in with the SDK's Authorization header.
 */
object RemoteSubtitleRequests {
	private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

	/**
	 * Search the server's subtitle providers for subtitles of [itemId] in [language], a three-letter language code.
	 */
	@JvmStatic
	fun search(api: ApiClient, itemId: UUID, language: String): Request = Request.Builder()
		.url(
			api.createUrl(
				"/Items/{itemId}/RemoteSearch/Subtitles/{language}",
				mapOf("itemId" to itemId, "language" to language),
			)
		)
		.header("Authorization", api.createAuthorizationHeader())
		.get()
		.build()

	/**
	 * Ask the server to download the subtitle [subtitleId] for [itemId]. The [json] body is sent as is.
	 */
	@JvmStatic
	fun download(api: ApiClient, itemId: UUID, subtitleId: String, json: String): Request = Request.Builder()
		.url(
			api.createUrl(
				"/Items/{itemId}/RemoteSearch/Subtitles/{subtitleId}",
				mapOf("itemId" to itemId, "subtitleId" to subtitleId),
			)
		)
		.header("Authorization", api.createAuthorizationHeader())
		.post(json.toRequestBody(jsonMediaType))
		.build()

	private fun ApiClient.createAuthorizationHeader() = AuthorizationHeaderBuilder.buildHeader(
		clientName = clientInfo.name,
		clientVersion = clientInfo.version,
		deviceId = deviceInfo.id,
		deviceName = deviceInfo.name,
		accessToken = accessToken,
	)
}
