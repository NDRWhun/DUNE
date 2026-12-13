package org.jellyfin.androidtv.ui.playback.intro

import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind

/**
 * The kinds of items the intro plays before.
 */
private val INTRO_KINDS = setOf(BaseItemKind.MOVIE, BaseItemKind.EPISODE)

/**
 * Whether the intro plays before a new playback request of [items], starting at [start].
 *
 * Only when [enabled], and when the request starts with a movie or an episode. The pre-roll trailers of cinema mode
 * come before the movie in the same request: the intro then plays before them, once for the whole request. A request
 * of trailers only, other videos, music and Live TV play without it. Episodes that follow in the queue never get it,
 * as the player starts them itself.
 */
fun shouldPlayIntro(enabled: Boolean, items: List<BaseItemDto>, start: Int): Boolean {
	if (!enabled) return false

	val first = items.drop(start.coerceAtLeast(0)).firstOrNull { it.type != BaseItemKind.TRAILER } ?: return false
	return first.type in INTRO_KINDS
}
