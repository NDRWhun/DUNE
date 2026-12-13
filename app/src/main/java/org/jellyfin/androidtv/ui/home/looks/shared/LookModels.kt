package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.compose.runtime.Immutable
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.JellyfinImageSource
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.util.UUID
import kotlin.time.Duration

/**
 * Everything a home look shows. The looks only read this state; [HomeLooksViewModel] fills it in section by
 * section, so a look can show the rows that are ready while the others still load.
 */
@Immutable
data class HomeLooksState(
	/**
	 * True until the first load of every section has finished.
	 */
	val loading: Boolean = true,
	/**
	 * True when nothing could be loaded at all, for example when the server can't be reached.
	 */
	val failed: Boolean = false,
	val user: LookUser? = null,
	/**
	 * Whether the clock setting allows a clock on browsing screens.
	 */
	val showClock: Boolean = true,
	/**
	 * The user's libraries in server order, Live TV included.
	 */
	val libraries: List<LookLibrary> = emptyList(),
	/**
	 * Hero items: unwatched movies (and series, when the carousel setting includes them) with a backdrop.
	 */
	val featured: List<LookItem> = emptyList(),
	val continueWatching: List<LookItem> = emptyList(),
	val nextUp: List<LookItem> = emptyList(),
	/**
	 * Unwatched movies from the last two years with the best community rating, best first.
	 */
	val topMovies: List<LookItem> = emptyList(),
	/**
	 * Unfinished series from the last two years with the best community rating, best first.
	 */
	val topShows: List<LookItem> = emptyList(),
	/**
	 * One "Recently added" row per library, in library order.
	 */
	val latest: List<LookRow> = emptyList(),
	/**
	 * One row per genre enabled in the genre row settings, in settings order.
	 */
	val genres: List<LookRow> = emptyList(),
	/**
	 * Titles similar to the movies watched last, or the latest titles when there is no history yet.
	 */
	val recommended: List<LookItem> = emptyList(),
	val favorites: List<LookItem> = emptyList(),
	/**
	 * Content of single libraries, loaded on request with [HomeLookActions.loadLibrary].
	 */
	val libraryContent: Map<UUID, LookLibraryContent> = emptyMap(),
) {
	val hasLiveTv: Boolean
		get() = libraries.any { it.collectionType == CollectionType.LIVETV }
}

/**
 * The hero and rows of a single library, for looks that show one library at a time.
 */
@Immutable
data class LookLibraryContent(
	/**
	 * True while the library loads. When it reloads, it still shows what it loaded before.
	 */
	val loading: Boolean = true,
	/**
	 * True when nothing of the library could be loaded. [HomeLookActions.retry] or [HomeLookActions.loadLibrary]
	 * loads it again.
	 */
	val failed: Boolean = false,
	val featured: List<LookItem> = emptyList(),
	val rows: List<LookRow> = emptyList(),
)

@Immutable
data class LookUser(
	val id: UUID,
	val name: String,
	val avatar: JellyfinImage? = null,
)

@Immutable
data class LookLibrary(
	val id: UUID,
	val name: String,
	val collectionType: CollectionType? = null,
	val image: JellyfinImage? = null,
)

enum class LookRowKind {
	CONTINUE_WATCHING,
	NEXT_UP,
	TOP_MOVIES,
	TOP_SHOWS,
	LATEST,
	GENRE,
	RECOMMENDED,
	FAVORITES,
}

@Immutable
data class LookRow(
	val kind: LookRowKind,
	val items: List<LookItem>,
	/**
	 * The library of a [LookRowKind.LATEST] row.
	 */
	val library: LookLibrary? = null,
	/**
	 * The genre of a [LookRowKind.GENRE] row.
	 */
	val genre: String? = null,
) {
	/**
	 * A key that stays the same when the row reloads, for lazy lists and for remembering focus.
	 */
	val key: String
		get() = when (kind) {
			LookRowKind.LATEST -> "latest:${library?.id}"
			LookRowKind.GENRE -> "genre:$genre"
			else -> kind.name
		}
}

@Immutable
data class LookItem(
	val id: UUID,
	val kind: BaseItemKind,
	val name: String,
	val seriesId: UUID? = null,
	val seriesName: String? = null,
	val seasonNumber: Int? = null,
	val episodeNumber: Int? = null,
	val overview: String? = null,
	val genres: List<String> = emptyList(),
	val year: Int? = null,
	val runtime: Duration? = null,
	val officialRating: String? = null,
	val communityRating: Float? = null,
	/**
	 * For a series the number of seasons, for a season the number of episodes.
	 */
	val childCount: Int? = null,
	val dateCreated: LocalDateTime? = null,
	/**
	 * For a series, when its newest episode was added.
	 */
	val dateLastMediaAdded: LocalDateTime? = null,
	/**
	 * For a series, whether new episodes still come out.
	 */
	val isContinuing: Boolean = false,
	/**
	 * For a continuing series, the days new episodes air on.
	 */
	val airDays: List<DayOfWeek> = emptyList(),
	/**
	 * How much of the item was watched, from 0 to 1, or null when it wasn't started.
	 */
	val progress: Float? = null,
	val played: Boolean = false,
	val favorite: Boolean = false,
	val images: LookImages = LookImages(),
) {
	/**
	 * The title to show, and the name of the item's tile: the series name for episodes, the item name otherwise.
	 * An episode's own name stays in [name], and [episodeLabel] gives its season and episode, like "S2:E5".
	 */
	val title: String
		get() = if (kind == BaseItemKind.EPISODE && !seriesName.isNullOrBlank()) seriesName else name
}

/**
 * The short season and episode label of an episode, like "S2:E5": [season] and [episode] write the two numbers,
 * like "S2" and "E5", and a missing number is left out. Null for other items and for episodes without numbers.
 * In a composable, `episodeLabel()` writes them with the app's strings.
 */
inline fun LookItem.episodeLabel(season: (Int) -> String, episode: (Int) -> String): String? {
	if (kind != BaseItemKind.EPISODE) return null

	val parts = listOfNotNull(seasonNumber?.let { season(it) }, episodeNumber?.let { episode(it) })
	return parts.joinToString(":").ifEmpty { null }
}

/**
 * The images of an item, picked for the shapes the looks use. Each one may come from the item itself or,
 * for episodes and seasons, from the series.
 */
@Immutable
data class LookImages(
	/**
	 * The item's own primary image (a poster for movies and series, a still for episodes).
	 */
	val primary: JellyfinImage? = null,
	/**
	 * A 2:3 poster: the item's primary image, and for episodes the poster of the series (or season), or else the
	 * episode's own picture. That isn't always a poster: an episode's own picture is a still, and a video without a
	 * poster has a frame of it as its primary image. Both are [isWide], and neither shows the title.
	 */
	val poster: JellyfinImage? = null,
	/**
	 * A wide 16:9 image for landscape tiles: the episode still, or the thumb, or the backdrop.
	 */
	val landscape: JellyfinImage? = null,
	/**
	 * A full-screen backdrop, from the item or its series.
	 */
	val backdrop: JellyfinImage? = null,
	/**
	 * The title logo, from the item or its series.
	 */
	val logo: JellyfinImage? = null,
) {
	/**
	 * Whether the [landscape] image already shows the title, so a wide tile doesn't need to add it. Only a Thumb
	 * image does, from the item, its parent or its series: it usually carries the title logo. Backdrops and episode
	 * stills never show the title, and many libraries have no Thumb images, so wide tiles often fall back to them.
	 */
	val landscapeShowsTitle: Boolean
		get() = landscape?.let { it.type == ImageType.THUMB && it.source in TITLE_THUMB_SOURCES } == true
}

/**
 * Where a Thumb image that shows the title can come from.
 */
private val TITLE_THUMB_SOURCES = setOf(JellyfinImageSource.ITEM, JellyfinImageSource.PARENT, JellyfinImageSource.SERIES)

/**
 * Whether the image is wider than tall: an episode still, or a frame of a video that has no poster, which never show
 * the title. Only an item's own primary image comes with its aspect ratio (see [LookQueries.fields]); an image
 * without one doesn't count as wide.
 */
val JellyfinImage.isWide: Boolean
	get() = (aspectRatio ?: 0f) > 1f
