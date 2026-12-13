package org.jellyfin.androidtv.ui.home.looks.shared

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.data.repository.ItemMutationRepository
import org.jellyfin.androidtv.data.repository.UserViewsRepository
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.UserSettingPreferences
import org.jellyfin.androidtv.preference.constant.ClockBehavior
import org.jellyfin.androidtv.ui.home.GenreManager
import org.jellyfin.androidtv.ui.home.getNextUpDateCutoff
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import org.jellyfin.sdk.model.api.request.GetLatestMediaRequest
import org.jellyfin.sdk.model.api.request.GetNextUpRequest
import org.jellyfin.sdk.model.api.request.GetResumeItemsRequest
import org.jellyfin.sdk.model.api.request.GetSimilarItemsRequest
import java.time.Clock
import java.time.LocalDateTime
import java.util.UUID

/**
 * [HomeLooksRepository] on top of the Jellyfin API, with the same queries as the rows of the original home
 * screen (continue watching, next up, recently added, suggestions, genre rows and the featured carousel).
 */
@Suppress("TooManyFunctions")
class HomeLooksRepositoryImpl(
	context: Context,
	private val api: ApiClient,
	private val userRepository: UserRepository,
	private val userViewsRepository: UserViewsRepository,
	private val userPreferences: UserPreferences,
	private val userSettingPreferences: UserSettingPreferences,
	private val itemMutationRepository: ItemMutationRepository,
	private val clock: Clock = Clock.systemDefaultZone(),
) : HomeLooksRepository {
	private companion object {
		/**
		 * Genre settings entries that are not genres but rows of their own.
		 */
		private val NOT_GENRES = setOf("SuggestedMovies", "Collections", "Music")
	}

	private val genreManager = GenreManager(context, userRepository, userPreferences, userSettingPreferences, api)
	private val items = ItemStore()

	override fun currentUser() = userRepository.currentUser.value?.toLookUser()

	override fun showClock() = when (userPreferences[UserPreferences.clockBehavior]) {
		ClockBehavior.ALWAYS, ClockBehavior.IN_MENUS -> true
		ClockBehavior.IN_VIDEO, ClockBehavior.NEVER -> false
	}

	override fun enabledGenres(): List<String> {
		// The genre manager keeps the settings for 5 minutes, read them again so changes show right away
		genreManager.clearEnabledGenresCache()
		return genreManager.getEnabledGenres()
			.map { it.name }
			.filterNot { it in NOT_GENRES }
	}

	override suspend fun libraries(): List<LookLibrary> {
		val views = userViewsRepository.views.first().toList()
		items.put("libraries", views)
		return views.map { it.toLookLibrary() }
	}

	override fun latestLibraries(libraries: List<LookLibrary>) = LookQueries.latestLibraries(
		libraries = libraries,
		userExcludes = userRepository.currentUser.value?.configuration?.latestItemsExcludes.orEmpty(),
	)

	override suspend fun featured(parentId: UUID?) = withContext(Dispatchers.IO) {
		val request = LookQueries.featured(
			sortBy = userPreferences[UserPreferences.carouselSortBy],
			includeSeries = userPreferences[UserPreferences.carouselIncludeSeries],
			parentId = parentId,
		)
		api.itemsApi.getItems(request).content.items.toLookItems("featured $parentId")
	}

	override suspend fun continueWatching(parentId: UUID?) = withContext(Dispatchers.IO) {
		val request = GetResumeItemsRequest(
			parentId = parentId,
			limit = LookQueries.ROW_LIMIT,
			mediaTypes = setOf(MediaType.VIDEO),
			excludeItemTypes = setOf(BaseItemKind.AUDIO_BOOK),
			fields = LookQueries.fields,
			enableImageTypes = LookQueries.imageTypes,
			imageTypeLimit = LookQueries.IMAGE_TYPE_LIMIT,
			enableTotalRecordCount = false,
		)
		api.itemsApi.getResumeItems(request).content.items.toLookItems("continue watching $parentId")
	}

	override suspend fun nextUp() = withContext(Dispatchers.IO) {
		val request = GetNextUpRequest(
			limit = LookQueries.ROW_LIMIT,
			enableResumable = false,
			// Like the Classic Next up rows, leave out shows that weren't watched within the "Next up date cutoff"
			nextUpDateCutoff = getNextUpDateCutoff(userPreferences[UserPreferences.homeNextUpMaxDays], LocalDateTime.now(clock)),
			fields = LookQueries.fields,
			enableImageTypes = LookQueries.imageTypes,
			imageTypeLimit = LookQueries.IMAGE_TYPE_LIMIT,
			enableTotalRecordCount = false,
		)
		api.tvShowsApi.getNextUp(request).content.items.toLookItems("next up")
	}

	override suspend fun latest(parentId: UUID?) = latestItems(parentId).toLookItems("latest $parentId")

	private suspend fun latestItems(parentId: UUID?) = withContext(Dispatchers.IO) {
		val request = GetLatestMediaRequest(
			parentId = parentId,
			groupItems = true,
			limit = LookQueries.ROW_LIMIT,
			fields = LookQueries.fields,
			enableImageTypes = LookQueries.imageTypes,
			imageTypeLimit = LookQueries.IMAGE_TYPE_LIMIT,
		)
		api.userLibraryApi.getLatestMedia(request).content
	}

	override suspend fun topTen(kind: BaseItemKind) = withContext(Dispatchers.IO) {
		val request = LookQueries.topTen(kind, LocalDateTime.now(clock))
		api.itemsApi.getItems(request).content.items.toLookItems("top $kind")
	}

	override suspend fun genre(name: String, parentId: UUID?) = withContext(Dispatchers.IO) {
		val request = LookQueries.genre(
			name = name,
			sortBy = userPreferences[UserPreferences.genreSortBy].itemSortBy,
			parentId = parentId,
		)
		api.itemsApi.getItems(request).content.items.toLookItems("genre $name $parentId")
	}

	override suspend fun recommended() = recommendedItems().toLookItems("recommended")

	private suspend fun recommendedItems() = withContext(Dispatchers.IO) {
		// Without the suggestions row, or without a watch history, recommend the latest titles
		if (!userSettingPreferences[userSettingPreferences.showSuggestedMoviesRow]) return@withContext latestItems(null)

		val watched = api.itemsApi.getItems(
			GetItemsRequest(
				includeItemTypes = setOf(BaseItemKind.MOVIE),
				filters = setOf(ItemFilter.IS_PLAYED),
				sortBy = setOf(ItemSortBy.DATE_PLAYED),
				sortOrder = setOf(SortOrder.DESCENDING),
				limit = LookQueries.RECOMMENDATION_SOURCES,
				recursive = true,
				enableImages = false,
				enableTotalRecordCount = false,
			)
		).content.items
		val watchedIds = watched.map { it.id }.toSet()

		val similar = watched.flatMap { movie ->
			api.libraryApi.getSimilarItems(
				GetSimilarItemsRequest(
					itemId = movie.id,
					limit = LookQueries.ROW_LIMIT / LookQueries.RECOMMENDATION_SOURCES,
					fields = LookQueries.fields,
				)
			).content.items
		}
			.filterNot { it.id in watchedIds }
			.distinctBy { it.id }

		similar.ifEmpty { latestItems(null) }
	}

	override suspend fun favorites() = withContext(Dispatchers.IO) {
		val request = GetItemsRequest(
			isFavorite = true,
			includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
			recursive = true,
			sortBy = setOf(ItemSortBy.SORT_NAME),
			sortOrder = setOf(SortOrder.ASCENDING),
			limit = LookQueries.ROW_LIMIT,
			fields = LookQueries.fields,
			enableImageTypes = LookQueries.imageTypes,
			imageTypeLimit = LookQueries.IMAGE_TYPE_LIMIT,
			enableTotalRecordCount = false,
		)
		api.itemsApi.getItems(request).content.items.toLookItems("favorites")
	}

	override fun baseItem(id: UUID) = items[id]

	override suspend fun itemToPlay(id: UUID) = withContext(Dispatchers.IO) {
		val item = api.userLibraryApi.getItem(id).content
		when (item.type) {
			BaseItemKind.SERIES, BaseItemKind.SEASON ->
				api.itemsApi.getItems(LookQueries.nextEpisode(item.id)).content.items.firstOrNull()

			else -> item
		}
	}

	override suspend fun setFavorite(id: UUID, favorite: Boolean) {
		itemMutationRepository.setFavorite(id, favorite)
	}

	/**
	 * Keeps the server items of [section] to open them later, and maps them for the looks.
	 */
	private fun List<BaseItemDto>.toLookItems(section: String): List<LookItem> {
		items.put(section, this)
		return map { it.toLookItem() }
	}

	/**
	 * The server items of every loaded section, to open what the looks show. A section replaces its items when
	 * it reloads, so this holds what the home screen shows and nothing more, and nothing it shows goes missing.
	 * Sections load in parallel, so access is synchronized.
	 */
	private class ItemStore {
		private val sections = mutableMapOf<String, List<BaseItemDto>>()

		@Synchronized
		fun put(section: String, items: List<BaseItemDto>) {
			sections[section] = items
		}

		@Synchronized
		operator fun get(id: UUID): BaseItemDto? = sections.values.firstNotNullOfOrNull { items ->
			items.find { it.id == id }
		}
	}
}
