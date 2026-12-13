package org.jellyfin.androidtv.ui.itemdetail

import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.audioApi
import java.util.UUID

private const val THEME_SONG_BITRATE = 128000

/**
 * Address of a theme song on the server, for [android.media.MediaPlayer], or null when no user is signed in.
 *
 * The server streams audio files without an access token, so the address does not contain one.
 */
fun createThemeSongUrl(api: ApiClient, trackId: UUID): String? {
	if (api.baseUrl == null || api.accessToken == null) return null

	return api.audioApi.getAudioStreamUrl(
		itemId = trackId,
		static = true,
		audioCodec = "mp3",
		audioBitRate = THEME_SONG_BITRATE,
	)
}
