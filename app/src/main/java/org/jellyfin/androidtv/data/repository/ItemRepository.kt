package org.jellyfin.androidtv.data.repository

import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.sdk.model.api.ItemFields

object ItemRepository {
	val itemFields = setOf(
		ItemFields.CAN_DELETE,
		ItemFields.CHANNEL_INFO,
		ItemFields.CHAPTERS,
		ItemFields.CHILD_COUNT,
		ItemFields.CUMULATIVE_RUN_TIME_TICKS,
		ItemFields.DATE_CREATED,
		ItemFields.DISPLAY_PREFERENCES_ID,
		ItemFields.GENRES,
		ItemFields.ITEM_COUNTS,
		ItemFields.MEDIA_SOURCE_COUNT,
		ItemFields.MEDIA_SOURCES,
		ItemFields.MEDIA_STREAMS,
		ItemFields.OVERVIEW,
		ItemFields.PATH,
		ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
		ItemFields.TAGLINES,
		ItemFields.TRICKPLAY,
	)

	/**
	 * Lighter fields for home screen rows. They leave out the media sources and streams, chapters, trickplay and
	 * path, which make the server's answers much larger and slower to read but which cards don't show. Opening an
	 * item or starting playback fetches it again with all fields. Width and height give the resolution badge on
	 * movie cards, and the other fields are cheap ones the home screen shows.
	 */
	val browseFields = setOf(
		ItemFields.CAN_DELETE,
		ItemFields.CHILD_COUNT,
		ItemFields.CUMULATIVE_RUN_TIME_TICKS,
		ItemFields.DATE_CREATED,
		ItemFields.DISPLAY_PREFERENCES_ID,
		ItemFields.GENRES,
		ItemFields.HEIGHT,
		ItemFields.ITEM_COUNTS,
		ItemFields.OVERVIEW,
		ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
		ItemFields.WIDTH,
	)

	/**
	 * [browseFields], plus the media sources while movie cards show the audio codec badge, which reads them.
	 */
	fun getBrowseFields(userPreferences: UserPreferences) = when {
		userPreferences[UserPreferences.showAudioCodecBadge] -> browseFields + ItemFields.MEDIA_SOURCES
		else -> browseFields
	}
}
