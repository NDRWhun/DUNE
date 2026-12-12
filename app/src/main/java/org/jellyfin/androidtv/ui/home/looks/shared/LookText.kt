package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import org.jellyfin.androidtv.R
import org.jellyfin.sdk.model.api.BaseItemKind
import java.time.LocalDateTime
import java.util.UUID
import kotlin.time.Duration

/**
 * Separator between the parts of a meta line, like "Drama · 2024 · 2h 12m".
 */
const val LOOK_META_SEPARATOR = " · "

/**
 * Items added within this many days count as recently added, and series with an episode added within this
 * many days have new episodes.
 */
const val LOOK_RECENT_DAYS = 14L

/**
 * Whether the item was added to the server in the last [days] days.
 */
fun LookItem.isRecentlyAdded(now: LocalDateTime, days: Long = LOOK_RECENT_DAYS) =
	dateCreated?.isAfter(now.minusDays(days)) == true

/**
 * Whether this is a series with an episode added in the last [days] days.
 */
fun LookItem.hasNewEpisodes(now: LocalDateTime, days: Long = LOOK_RECENT_DAYS) =
	kind == BaseItemKind.SERIES && dateLastMediaAdded?.isAfter(now.minusDays(days)) == true

/**
 * A runtime in whole hours and the remaining minutes, rounded to the nearest minute.
 */
fun Duration.toHoursAndMinutes(): Pair<Int, Int> {
	val minutes = ((inWholeSeconds + SECONDS_PER_MINUTE / 2) / SECONDS_PER_MINUTE).toInt()
	return minutes / MINUTES_PER_HOUR to minutes % MINUTES_PER_HOUR
}

private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60

/**
 * The runtime as "2h 12m" or "45m", or null when unknown.
 */
@Composable
fun LookItem.runtimeText(): String? {
	val (hours, minutes) = runtime?.toHoursAndMinutes() ?: return null
	return when {
		hours > 0 -> stringResource(R.string.home_looks_runtime_hours, hours, minutes)
		minutes > 0 -> stringResource(R.string.home_looks_runtime_minutes, minutes)
		else -> null
	}
}

/**
 * "3 seasons" for a series, or null for other items.
 */
@Composable
fun LookItem.seasonsText(): String? {
	val seasons = childCount?.takeIf { kind == BaseItemKind.SERIES && it > 0 } ?: return null
	return pluralStringResource(R.plurals.home_looks_seasons, seasons, seasons)
}

/**
 * The runtime of a movie or the seasons of a series, whichever applies.
 */
@Composable
fun LookItem.runtimeOrSeasons(): String? = if (kind == BaseItemKind.SERIES) seasonsText() else runtimeText()

/**
 * "S1:E4" for an episode, or null for other items.
 */
@Composable
fun LookItem.episodeLabel(): String? {
	if (kind != BaseItemKind.EPISODE) return null
	val season = seasonNumber?.let { stringResource(R.string.lbl_season_number, it) }
	val episode = episodeNumber?.let { stringResource(R.string.lbl_episode_number, it) }
	return listOfNotNull(season, episode).joinToString(":").ifEmpty { null }
}

/**
 * The title of a row.
 */
@Composable
fun lookRowTitle(row: LookRow): String = when (row.kind) {
	LookRowKind.CONTINUE_WATCHING -> stringResource(R.string.lbl_continue_watching)
	LookRowKind.NEXT_UP -> stringResource(R.string.lbl_next_up)
	LookRowKind.TOP_MOVIES -> stringResource(R.string.home_looks_top_movies)
	LookRowKind.TOP_SHOWS -> stringResource(R.string.home_looks_top_shows)
	LookRowKind.LATEST -> row.library?.name?.takeIf { it.isNotBlank() }
		?.let { stringResource(R.string.lbl_latest_in, it) }
		?: stringResource(R.string.lbl_latest)
	LookRowKind.GENRE -> row.genre.orEmpty()
	LookRowKind.RECOMMENDED -> stringResource(R.string.home_looks_recommended)
	LookRowKind.FAVORITES -> stringResource(R.string.lbl_favorites)
}

/**
 * The rows of the home page in the usual order: continue watching, next up, Top 10 movies, recently added per
 * library, Top 10 shows and the genre rows. Empty rows are left out.
 */
fun HomeLooksState.standardRows(): List<LookRow> = buildList {
	add(LookRow(LookRowKind.CONTINUE_WATCHING, continueWatching))
	add(LookRow(LookRowKind.NEXT_UP, nextUp))
	add(LookRow(LookRowKind.TOP_MOVIES, topMovies))
	addAll(latest)
	add(LookRow(LookRowKind.TOP_SHOWS, topShows))
	addAll(genres)
}.filter { it.items.isNotEmpty() }

/**
 * The ids of the items in today's Top 10 rows, for a "Top 10" badge.
 */
fun HomeLooksState.topTenIds(): Set<UUID> = (topMovies + topShows).mapTo(mutableSetOf()) { it.id }
