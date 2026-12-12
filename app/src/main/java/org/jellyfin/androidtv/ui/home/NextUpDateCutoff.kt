package org.jellyfin.androidtv.ui.home

import java.time.LocalDateTime

/**
 * Oldest last-watched date a show may have to still be listed in Next up, from the "Next up date cutoff" setting
 * ([org.jellyfin.androidtv.preference.UserPreferences.homeNextUpMaxDays]). Null when the setting is off (0 days).
 */
fun getNextUpDateCutoff(maxDays: Int, now: LocalDateTime = LocalDateTime.now()): LocalDateTime? =
	maxDays.takeIf { it > 0 }?.let { now.minusDays(it.toLong()) }
