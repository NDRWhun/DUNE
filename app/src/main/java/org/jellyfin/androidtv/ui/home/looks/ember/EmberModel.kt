package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.LookRowKind
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.home.looks.shared.hasNewEpisodes
import org.jellyfin.androidtv.ui.home.looks.shared.isRecentlyAdded
import org.jellyfin.androidtv.ui.home.looks.shared.isWide
import org.jellyfin.androidtv.ui.home.looks.shared.standardRows
import org.jellyfin.androidtv.ui.home.looks.shared.topTenIds
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.time.LocalDateTime
import java.util.UUID

/**
 * The pages of the Ember look, picked in its top menu.
 */
internal enum class EmberPage {
	HOME,

	/**
	 * The first TV show library.
	 */
	SHOWS,

	/**
	 * The first movie library.
	 */
	MOVIES,

	/**
	 * The user's page: their avatar and name, favorites, continue watching and the libraries.
	 */
	MY,
}

/**
 * The text items of the top menu, in menu order. Live TV opens the guide instead of a page.
 */
internal enum class EmberMenuEntry(val page: EmberPage?, val item: EmberMenuItem) {
	HOME(EmberPage.HOME, EmberMenuItem.HOME),
	SHOWS(EmberPage.SHOWS, EmberMenuItem.SHOWS),
	MOVIES(EmberPage.MOVIES, EmberMenuItem.MOVIES),
	LIVE_TV(null, EmberMenuItem.LIVE_TV),
	MY(EmberPage.MY, EmberMenuItem.MY),
}

/**
 * The menu items for the user's libraries: Shows, Movies and Live TV only show when the server has them.
 */
internal fun emberMenuEntries(libraries: List<LookLibrary>): List<EmberMenuEntry> = buildList {
	add(EmberMenuEntry.HOME)
	if (libraries.any { it.collectionType == CollectionType.TVSHOWS }) add(EmberMenuEntry.SHOWS)
	if (libraries.any { it.collectionType == CollectionType.MOVIES }) add(EmberMenuEntry.MOVIES)
	if (libraries.any { it.collectionType == CollectionType.LIVETV }) add(EmberMenuEntry.LIVE_TV)
	add(EmberMenuEntry.MY)
}

/**
 * The page to show: the selected one, or the home page when the menu doesn't offer it (anymore).
 */
internal fun emberShownPage(selected: EmberPage, entries: List<EmberMenuEntry>): EmberPage =
	if (entries.any { it.page == selected }) selected else EmberPage.HOME

/**
 * The library a page shows, for the pages of one library.
 */
internal fun emberPageLibrary(libraries: List<LookLibrary>, page: EmberPage): LookLibrary? = when (page) {
	EmberPage.SHOWS -> libraries.firstOrNull { it.collectionType == CollectionType.TVSHOWS }
	EmberPage.MOVIES -> libraries.firstOrNull { it.collectionType == CollectionType.MOVIES }
	EmberPage.HOME, EmberPage.MY -> null
}

/**
 * A row of a page.
 */
@Immutable
internal sealed interface EmberShelf {
	/**
	 * Stays the same when the row reloads, for the lists and for remembering focus.
	 */
	val key: String

	/**
	 * The keys of the titles in the row, in order.
	 */
	val itemKeys: List<String>
}

/**
 * A row of titles.
 */
@Immutable
internal data class EmberItemShelf(val row: LookRow) : EmberShelf {
	override val key: String
		get() = row.key

	/**
	 * Whether this is a Top 10 row, with the rank before each poster.
	 */
	val ranked: Boolean
		get() = row.kind == LookRowKind.TOP_MOVIES || row.kind == LookRowKind.TOP_SHOWS

	/**
	 * The titles, each one once: the lists need unique keys.
	 */
	val items: List<LookItem> = row.items.distinctBy { it.id }

	override val itemKeys: List<String> = items.map { it.id.toString() }
}

/**
 * The row of the user's libraries, which open the library screens.
 */
@Immutable
internal data class EmberLibraryShelf(val libraries: List<LookLibrary>) : EmberShelf {
	override val key: String
		get() = KEY

	override val itemKeys: List<String> = libraries.map { it.id.toString() }

	companion object {
		const val KEY = "libraries"
	}
}

/**
 * The top of the My page: the user's avatar and name, and buttons to change the avatar and to switch users. The
 * buttons take focus like the titles of a row.
 */
@Immutable
internal data class EmberProfileShelf(val user: LookUser?) : EmberShelf {
	override val key: String
		get() = KEY

	override val itemKeys: List<String> = EmberProfileButton.entries.map { it.name }

	companion object {
		const val KEY = "profile"
	}
}

/**
 * The buttons of the My page's top, from left to right.
 */
internal enum class EmberProfileButton(@StringRes val label: Int) {
	CHANGE_AVATAR(R.string.look_profile_change_avatar),
	SWITCH_USER(R.string.look_profile_switch_user),
}

/**
 * The rows of a page, without empty rows.
 * - Home: continue watching, next up, Top 10 movies, recently added per library, Top 10 shows and the genre rows.
 * - Shows and Movies: the library's continue watching row, then next up and the Top 10 of that kind, then the
 *   library's recently added and genre rows. Nothing until the library has loaded, or when it failed.
 * - My page: the user's avatar and name, then favorites, continue watching and the libraries. It starts with
 *   something of its own: the first rows of the home page are continue watching and next up too.
 */
internal fun HomeLooksState.emberShelves(page: EmberPage): List<EmberShelf> {
	val rows = when (page) {
		EmberPage.HOME -> standardRows()
		EmberPage.SHOWS -> libraryPageRows(
			page,
			LookRow(LookRowKind.NEXT_UP, nextUp),
			LookRow(LookRowKind.TOP_SHOWS, topShows),
		)

		EmberPage.MOVIES -> libraryPageRows(page, LookRow(LookRowKind.TOP_MOVIES, topMovies))
		EmberPage.MY -> listOf(
			LookRow(LookRowKind.FAVORITES, favorites),
			LookRow(LookRowKind.CONTINUE_WATCHING, continueWatching),
		)
	}

	val shelves = rows
		.filter { it.items.isNotEmpty() }
		.map<LookRow, EmberShelf> { EmberItemShelf(it) }
	if (page != EmberPage.MY) return shelves.distinctBy { it.key }

	val libraryShelf = if (libraries.isNotEmpty()) listOf(EmberLibraryShelf(libraries)) else emptyList()
	return (listOf<EmberShelf>(EmberProfileShelf(user)) + shelves + libraryShelf).distinctBy { it.key }
}

private fun HomeLooksState.libraryPageRows(page: EmberPage, vararg serverRows: LookRow): List<LookRow> {
	val library = emberPageLibrary(libraries, page) ?: return emptyList()
	val content = libraryContent[library.id] ?: return emptyList()
	if (content.rows.isEmpty() && (content.loading || content.failed)) return emptyList()

	val (resume, rest) = content.rows.partition { it.kind == LookRowKind.CONTINUE_WATCHING }
	return resume + serverRows + rest
}

/**
 * What a page shows instead of rows while it has none.
 */
internal enum class EmberPageStatus {
	LOADING,
	FAILED,
	EMPTY,
	READY,
}

internal fun HomeLooksState.emberPageStatus(page: EmberPage, shelves: List<EmberShelf>): EmberPageStatus {
	if (shelves.isNotEmpty()) return EmberPageStatus.READY

	val library = emberPageLibrary(libraries, page)
	if (library == null) {
		return when {
			loading -> EmberPageStatus.LOADING
			failed -> EmberPageStatus.FAILED
			else -> EmberPageStatus.EMPTY
		}
	}

	val content = libraryContent[library.id]
	return when {
		content == null || content.loading -> EmberPageStatus.LOADING
		content.failed -> EmberPageStatus.FAILED
		else -> EmberPageStatus.EMPTY
	}
}

/**
 * The badges of an expanded tile, in the order they show from left to right.
 */
internal enum class EmberBadge {
	/**
	 * A series with an episode added in the last 14 days.
	 */
	NEW_EPISODES,

	/**
	 * A title added in the last 14 days.
	 */
	RECENTLY_ADDED,

	/**
	 * A title in today's Top 10 rows.
	 */
	TOP_TEN,
}

/**
 * The badges of [item]. A series with new episodes doesn't also count as recently added. An episode (in
 * continue watching and next up) shows the badges of its [series] when that is known: its own date says
 * nothing about the show.
 */
internal fun emberBadges(
	item: LookItem,
	now: LocalDateTime,
	topTen: Set<UUID>,
	series: LookItem? = null,
): List<EmberBadge> = buildList {
	val title = if (item.kind == BaseItemKind.EPISODE) series else item
	if (title == null) return@buildList

	when {
		title.hasNewEpisodes(now) -> add(EmberBadge.NEW_EPISODES)
		title.isRecentlyAdded(now) -> add(EmberBadge.RECENTLY_ADDED)
	}
	if (title.id in topTen) add(EmberBadge.TOP_TEN)
}

/**
 * What the badges of the titles are worked out from: today's Top 10 and the series in the rows, for the
 * episodes of those series.
 */
@Immutable
internal data class EmberBadgeSource(
	val topTen: Set<UUID> = emptySet(),
	val series: Map<UUID, LookItem> = emptyMap(),
) {
	fun badges(item: LookItem, now: LocalDateTime): List<EmberBadge> =
		emberBadges(item, now, topTen, item.seriesId?.let { series[it] })
}

internal fun HomeLooksState.emberBadgeSource(): EmberBadgeSource {
	val rows = latest + genres + libraryContent.values.flatMap { it.rows }
	val items = topShows + favorites + featured + recommended + rows.flatMap { it.items }
	return EmberBadgeSource(
		topTen = topTenIds(),
		series = items.filter { it.kind == BaseItemKind.SERIES }.associateBy { it.id },
	)
}

/**
 * The parts of the details line under a row: "Genre · Year · Runtime or seasons · Rating", or for an episode
 * "S1:E4 · Episode name · Runtime · Rating".
 *
 * @param length the runtime, or for a series the number of seasons
 * @param episode the episode label, like "S1:E4"
 */
internal fun emberMetaParts(item: LookItem, length: String?, episode: String?): List<String> =
	if (item.kind == BaseItemKind.EPISODE) {
		listOfNotNull(episode, item.name.takeIf { it.isNotBlank() }, length, item.officialRating)
	} else {
		listOfNotNull(item.genres.firstOrNull(), item.year?.toString(), length, item.officialRating)
	}

/**
 * The wide picture of an expanded tile: the backdrop, another wide image, or else the poster, which is then
 * cropped to the tile. It is requested at the size of the tile, so even the poster shows sharp.
 */
internal val LookItem.emberWideImage: JellyfinImage?
	get() = images.backdrop ?: images.landscape ?: images.poster

/**
 * Whether the wide picture of an expanded tile shows the title by itself, so the tile doesn't add the logo or the
 * title: only a Thumb image does, which the tile shows for a title without a backdrop. Backdrops and episode stills
 * never show the title, and a poster cropped to the tile mostly loses it.
 */
internal val LookItem.emberWideImageShowsTitle: Boolean
	get() = images.landscapeShowsTitle && emberWideImage == images.landscape

/**
 * The poster of a tile, which shows the title. Two pictures without the title can come in its place: an episode
 * whose series has no poster has its own picture there, a still from the episode, and a video without a poster, like
 * a home video, has a frame of it as its primary image. Both are wider than tall ([isWide]). The tile then shows the
 * title instead, like a title without a poster.
 */
internal val LookItem.emberPoster: JellyfinImage?
	get() = images.poster?.takeUnless { it.isWide || (kind == BaseItemKind.EPISODE && it.item == id) }

/**
 * What a tile shows besides its title: the Top 10 rank before it, and the badges while it is expanded.
 */
@Immutable
internal data class EmberTileExtras(
	val rank: Int? = null,
	val badges: List<EmberBadge> = emptyList(),
)

/**
 * The width of the box of a Top 10 rank. The numeral fills its height; "10" gets a wider box.
 */
internal fun emberNumeralWidth(rank: Int): Dp = if (rank >= TWO_DIGITS) EmberDimens.NumeralWideWidth else EmberDimens.NumeralWidth

private const val TWO_DIGITS = 10
