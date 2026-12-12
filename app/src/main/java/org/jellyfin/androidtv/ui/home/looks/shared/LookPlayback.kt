package org.jellyfin.androidtv.ui.home.looks.shared

import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.extensions.ticks
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val PLAYABLE_KINDS = setOf(
	BaseItemKind.MOVIE,
	BaseItemKind.EPISODE,
	BaseItemKind.VIDEO,
	BaseItemKind.MUSIC_VIDEO,
	BaseItemKind.TRAILER,
	BaseItemKind.SERIES,
	BaseItemKind.SEASON,
)

/**
 * Whether [HomeLookActions.playItem] starts playback of the item. Other items, like albums, photos and folders,
 * open instead.
 */
val LookItem.playsDirectly: Boolean
	get() = kind in PLAYABLE_KINDS

/**
 * Where playback of [item] starts, in milliseconds: where it was left, minus the resume preroll setting
 * ([resumePreroll], in seconds), like the Resume button of the details screen. Zero when it wasn't started.
 */
fun lookStartPosition(item: BaseItemDto, resumePreroll: String): Int {
	val position = item.userData?.playbackPositionTicks?.ticks ?: Duration.ZERO
	if (position <= Duration.ZERO) return 0

	val preroll = resumePreroll.toIntOrNull()?.seconds ?: Duration.ZERO
	return (position - preroll).coerceAtLeast(Duration.ZERO).inWholeMilliseconds.toInt()
}
