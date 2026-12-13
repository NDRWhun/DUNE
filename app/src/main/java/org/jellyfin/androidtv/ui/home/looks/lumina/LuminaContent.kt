package org.jellyfin.androidtv.ui.home.looks.lumina

import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.LookRowKind
import org.jellyfin.androidtv.ui.home.looks.shared.hasNewEpisodes
import org.jellyfin.androidtv.ui.home.looks.shared.isRecentlyAdded
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * At most this many libraries get a tab next to "For you".
 */
internal const val LUMINA_LIBRARY_TABS = 3

/**
 * A series with an episode added in the last this many days shows "New episodes" in the hero.
 */
internal const val LUMINA_NEW_EPISODES_DAYS = 7L

/**
 * The libraries that get a tab next to "For you": the first movie and series libraries, in server order.
 * Other libraries (music, photos, Live TV) have no hero to show.
 */
internal fun luminaTabLibraries(libraries: List<LookLibrary>): List<LookLibrary> = libraries
	.filter { it.collectionType == CollectionType.MOVIES || it.collectionType == CollectionType.TVSHOWS }
	.take(LUMINA_LIBRARY_TABS)

/**
 * What a tab shows: its hero items and rows.
 */
internal data class LuminaContent(
	val featured: List<LookItem>,
	val rows: List<LookRow>,
	val loading: Boolean,
	val failed: Boolean,
)

/**
 * The content of the "For you" tab when [library] is null, or of a library tab. A library that wasn't loaded
 * yet is loading.
 */
internal fun HomeLooksState.luminaContent(library: LookLibrary?): LuminaContent {
	if (library == null) {
		return LuminaContent(
			featured = featured.distinctBy { it.id },
			rows = luminaForYouRows(),
			loading = loading,
			failed = failed,
		)
	}

	val content = libraryContent[library.id]
	return LuminaContent(
		featured = content?.featured.orEmpty().distinctBy { it.id },
		rows = content?.rows.orEmpty().cleaned(),
		loading = content?.loading ?: true,
		failed = content?.failed ?: false,
	)
}

/**
 * The rows of the "For you" tab: what to watch next first, then recommendations, the Top 10 and recently added
 * rows, the watchlist (favorites) and the genre rows.
 */
internal fun HomeLooksState.luminaForYouRows(): List<LookRow> = buildList {
	add(LookRow(LookRowKind.CONTINUE_WATCHING, continueWatching))
	add(LookRow(LookRowKind.NEXT_UP, nextUp))
	add(LookRow(LookRowKind.RECOMMENDED, recommended))
	add(LookRow(LookRowKind.TOP_MOVIES, topMovies))
	addAll(latest)
	add(LookRow(LookRowKind.TOP_SHOWS, topShows))
	add(LookRow(LookRowKind.FAVORITES, favorites))
	addAll(genres)
}.cleaned()

/**
 * Leaves out empty rows, and rows or items that show up twice: the lazy lists key them, and a key may only be
 * used once.
 */
private fun List<LookRow>.cleaned(): List<LookRow> = filter { it.items.isNotEmpty() }
	.distinctBy { it.key }
	.map { row -> row.copy(items = row.items.distinctBy { it.id }) }

/**
 * The status line of the hero, above the meta line.
 */
internal sealed interface LuminaStatus {
	/**
	 * A continuing series: "New episode every Friday".
	 */
	data class NewEpisodeEvery(val days: List<DayOfWeek>) : LuminaStatus

	/**
	 * A series with an episode added in the last [LUMINA_NEW_EPISODES_DAYS] days.
	 */
	data object NewEpisodes : LuminaStatus

	/**
	 * A movie added recently.
	 */
	data object NewMovie : LuminaStatus
}

/**
 * The status line of a hero item, or null when there is nothing new to say.
 */
internal fun luminaHeroStatus(item: LookItem, now: LocalDateTime): LuminaStatus? = when {
	item.kind == BaseItemKind.SERIES && item.isContinuing && item.airDays.isNotEmpty() ->
		LuminaStatus.NewEpisodeEvery(item.airDays.distinct().sorted())

	item.hasNewEpisodes(now, LUMINA_NEW_EPISODES_DAYS) -> LuminaStatus.NewEpisodes
	item.kind == BaseItemKind.MOVIE && item.isRecentlyAdded(now) -> LuminaStatus.NewMovie
	else -> null
}

/**
 * The badges in the corner of a tile.
 */
internal enum class LuminaBadge {
	NEW_EPISODE,
	NEW_MOVIE,
}

/**
 * The badge of a tile: series with new episodes, and episodes and movies that were added recently and not
 * started yet.
 */
internal fun luminaTileBadge(item: LookItem, now: LocalDateTime): LuminaBadge? {
	val unstarted = item.progress == null && !item.played
	return when (item.kind) {
		BaseItemKind.SERIES -> LuminaBadge.NEW_EPISODE.takeIf { item.hasNewEpisodes(now) }
		BaseItemKind.EPISODE -> LuminaBadge.NEW_EPISODE.takeIf { unstarted && item.isRecentlyAdded(now) }
		BaseItemKind.MOVIE -> LuminaBadge.NEW_MOVIE.takeIf { unstarted && item.isRecentlyAdded(now) }
		else -> null
	}
}

/**
 * The library named above the hero title: the library of the tab, or on "For you" the only library of the
 * item's kind. Items don't say which library they are in, so with two movie libraries a movie shows no name
 * rather than a wrong one.
 */
internal fun luminaHeroLibrary(item: LookItem, libraries: List<LookLibrary>, shown: LookLibrary?): LookLibrary? {
	if (shown != null) return shown

	val collectionType = when (item.kind) {
		BaseItemKind.MOVIE -> CollectionType.MOVIES
		BaseItemKind.SERIES, BaseItemKind.SEASON, BaseItemKind.EPISODE -> CollectionType.TVSHOWS
		else -> return null
	}
	return libraries.singleOrNull { it.collectionType == collectionType }
}

/**
 * The hero items to load ahead: the next [count] after [active], so they show without a delay when the hero
 * moves on.
 */
internal fun <T> luminaUpcoming(items: List<T>, active: Int, count: Int): List<T> {
	if (items.size < 2) return emptyList()
	return (1..count.coerceAtMost(items.size - 1)).map { items[Math.floorMod(active + it, items.size)] }
}
