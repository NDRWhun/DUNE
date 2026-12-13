package org.jellyfin.androidtv.ui.intro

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

/**
 * Whether the intro plays when the main screen of the app opens, before the home screen.
 *
 * Only when [enabled], and only the first time the main screen opens since the app was started ([firstStart]),
 * which is after the sign-in. Not when the main screen is [restored], for example after a configuration change, and
 * not when the app was opened to show something ([opensContent]), like an item from the launcher or a search.
 */
fun shouldPlayIntroOnStart(enabled: Boolean, firstStart: Boolean, restored: Boolean, opensContent: Boolean): Boolean =
	enabled && firstStart && !restored && !opensContent

/**
 * Remembers whether the main screen already opened since the app was started. The app process keeps it, so it starts
 * over only with a new start of the app, not when the app comes back from the background.
 */
object StartupIntro {
	private var pending = true

	/**
	 * True the first time it is called since the app was started, false afterwards.
	 */
	fun takeFirstStart(): Boolean {
		val first = pending
		pending = false
		return first
	}
}
