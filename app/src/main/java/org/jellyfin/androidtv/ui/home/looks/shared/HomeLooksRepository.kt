package org.jellyfin.androidtv.ui.home.looks.shared

import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.preference.constant.CarouselSortBy
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import java.time.LocalDateTime
import java.util.UUID

/**
 * Loads what the home looks show. Every function asks the server for one section.
 */
@Suppress("TooManyFunctions")
interface HomeLooksRepository {
	fun currentUser(): LookUser?

	/**
	 * Whether the clock setting allows a clock on browsing screens.
	 */
	fun showClock(): Boolean

	/**
	 * The names of the genres enabled in the genre row settings, in settings order.
	 */
	fun enabledGenres(): List<String>

	suspend fun libraries(): List<LookLibrary>

	/**
	 * The libraries that get a "Recently added" row.
	 */
	fun latestLibraries(libraries: List<LookLibrary>): List<LookLibrary>

	suspend fun featured(parentId: UUID? = null): List<LookItem>
	suspend fun continueWatching(parentId: UUID? = null): List<LookItem>
	suspend fun nextUp(): List<LookItem>
	suspend fun latest(parentId: UUID? = null): List<LookItem>
	suspend fun topTen(kind: BaseItemKind): List<LookItem>
	suspend fun genre(name: String, parentId: UUID? = null): List<LookItem>
	suspend fun recommended(): List<LookItem>
	suspend fun favorites(): List<LookItem>

	/**
	 * The server item behind a loaded [LookItem] or [LookLibrary], to open it with the existing screens. Null
	 * when the item isn't loaded (anymore).
	 */
	fun baseItem(id: UUID): BaseItemDto?

	/**
	 * The full server item to play for an item: the item itself, or for a series or season the first episode
	 * that wasn't watched yet. Null when a series or season has no episode left to watch.
	 */
	suspend fun itemToPlay(id: UUID): BaseItemDto?

	/**
	 * Adds an item to the user's favorites, or removes it.
	 */
	suspend fun setFavorite(id: UUID, favorite: Boolean)
}

/**
 * What the looks ask the server for: only the fields and image types they show.
 */
object LookQueries {
	/**
	 * Items per row.
	 */
	const val ROW_LIMIT = 20

	/**
	 * Hero items.
	 */
	const val FEATURED_LIMIT = 10

	const val TOP_TEN_LIMIT = 10

	/**
	 * Recently watched movies to base recommendations on.
	 */
	const val RECOMMENDATION_SOURCES = 2

	/**
	 * How far back the Top 10 rows look, by premiere date.
	 */
	const val TOP_TEN_YEARS = 2L

	/**
	 * Overview, genres and child count (seasons) for the details lines, the dates for the "new" badges, and the
	 * aspect ratio of the primary image, which tells a wide picture (an episode still or a frame of a video) from a
	 * poster (see [isWide]), like the Classic rows do. Year, runtime, official rating, community rating, series
	 * status and air days are always included.
	 */
	val fields = setOf(
		ItemFields.OVERVIEW,
		ItemFields.GENRES,
		ItemFields.CHILD_COUNT,
		ItemFields.DATE_CREATED,
		ItemFields.DATE_LAST_MEDIA_ADDED,
		ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
	)

	val imageTypes = setOf(
		ImageType.PRIMARY,
		ImageType.BACKDROP,
		ImageType.THUMB,
		ImageType.LOGO,
	)

	/**
	 * One image of each type is enough, the looks never show a second backdrop.
	 */
	const val IMAGE_TYPE_LIMIT = 1

	/**
	 * Libraries without a "Recently added" row, like the original home screen.
	 */
	val latestExcludedCollectionTypes = setOf(
		CollectionType.PLAYLISTS,
		CollectionType.LIVETV,
		CollectionType.BOXSETS,
		CollectionType.BOOKS,
	)

	/**
	 * The Top 10 row of [kind] (movies or series): titles that premiered in the last two years and that the
	 * user hasn't finished, best community rating first.
	 */
	fun topTen(kind: BaseItemKind, now: LocalDateTime) = GetItemsRequest(
		includeItemTypes = setOf(kind),
		recursive = true,
		filters = setOf(ItemFilter.IS_UNPLAYED),
		minPremiereDate = now.minusYears(TOP_TEN_YEARS),
		sortBy = listOf(ItemSortBy.COMMUNITY_RATING, ItemSortBy.SORT_NAME),
		sortOrder = listOf(SortOrder.DESCENDING, SortOrder.ASCENDING),
		limit = TOP_TEN_LIMIT,
		fields = fields,
		enableImageTypes = imageTypes,
		imageTypeLimit = IMAGE_TYPE_LIMIT,
		enableTotalRecordCount = false,
	)

	/**
	 * Hero items: unwatched titles with a backdrop, sorted like the featured carousel of the original home
	 * screen. In a single library both movies and series are included.
	 */
	fun featured(
		sortBy: CarouselSortBy,
		includeSeries: Boolean,
		parentId: UUID?,
	) = GetItemsRequest(
		parentId = parentId,
		includeItemTypes = if (includeSeries || parentId != null) {
			setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)
		} else {
			setOf(BaseItemKind.MOVIE)
		},
		recursive = true,
		filters = setOf(ItemFilter.IS_UNPLAYED),
		imageTypes = setOf(ImageType.BACKDROP),
		sortBy = setOf(sortBy.itemSortBy),
		sortOrder = setOf(SortOrder.DESCENDING),
		limit = FEATURED_LIMIT,
		fields = fields,
		enableImageTypes = imageTypes,
		imageTypeLimit = IMAGE_TYPE_LIMIT,
		enableTotalRecordCount = false,
	)

	/**
	 * Movies and series of one genre, sorted with the genre row sort setting.
	 */
	fun genre(name: String, sortBy: ItemSortBy, parentId: UUID?) = GetItemsRequest(
		parentId = parentId,
		genres = setOf(name),
		includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
		recursive = true,
		sortBy = setOf(sortBy),
		sortOrder = setOf(SortOrder.DESCENDING),
		limit = ROW_LIMIT,
		fields = fields,
		enableImageTypes = imageTypes,
		imageTypeLimit = IMAGE_TYPE_LIMIT,
		enableTotalRecordCount = false,
	)

	/**
	 * The episode a series or season plays, like the Play button of the details screen: the first one that
	 * wasn't watched yet, with everything playback needs.
	 */
	fun nextEpisode(parentId: UUID) = GetItemsRequest(
		parentId = parentId,
		includeItemTypes = setOf(BaseItemKind.EPISODE),
		recursive = true,
		isMissing = false,
		filters = setOf(ItemFilter.IS_UNPLAYED),
		sortBy = listOf(ItemSortBy.PARENT_INDEX_NUMBER, ItemSortBy.INDEX_NUMBER, ItemSortBy.SORT_NAME),
		limit = 1,
		fields = ItemRepository.itemFields,
		enableTotalRecordCount = false,
	)

	/**
	 * The libraries that get a "Recently added" row: not the excluded collection types, and not the libraries
	 * the user excluded from latest media in their server settings.
	 */
	fun latestLibraries(libraries: List<LookLibrary>, userExcludes: Collection<UUID>) = libraries.filterNot { library ->
		library.collectionType in latestExcludedCollectionTypes || library.id in userExcludes
	}
}
