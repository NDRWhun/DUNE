package org.jellyfin.androidtv.ui.playback

import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.subtitleApi
import org.jellyfin.sdk.api.client.extensions.videoApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream

// Addresses that ExternalPlayerActivity hands to another player app. The server sends the original video file and
// subtitle files without an access token, so these addresses do not contain one.

/**
 * Address of the original video file of [mediaSource].
 */
fun createExternalPlayerVideoUrl(api: ApiClient, item: BaseItemDto, mediaSource: MediaSourceInfo): String =
	api.videoApi.getVideoStreamUrl(
		itemId = item.id,
		mediaSourceId = mediaSource.id,
		static = true,
	)

/**
 * Address of the subtitle file [subtitle] of [mediaSource], in the format of its codec, or srt when the codec is not
 * known.
 */
fun createExternalPlayerSubtitleUrl(
	api: ApiClient,
	item: BaseItemDto,
	mediaSource: MediaSourceInfo,
	subtitle: MediaStream,
): String = api.subtitleApi.getSubtitleUrl(
	routeItemId = item.id,
	routeMediaSourceId = requireNotNull(mediaSource.id) { "Media source of ${item.id} has no id" },
	routeIndex = subtitle.index,
	routeFormat = subtitle.codec?.lowercase() ?: "srt",
)
