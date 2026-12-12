package org.jellyfin.androidtv.ui.home.looks.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.preference.constant.CarouselSortBy
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import java.time.LocalDateTime
import java.util.UUID

class LookQueriesTests : FunSpec({
	test("Top 10 asks for the best rated unwatched titles of the last two years") {
		val request = LookQueries.topTen(BaseItemKind.MOVIE, LocalDateTime.of(2026, 12, 12, 20, 41))

		request.includeItemTypes shouldBe setOf(BaseItemKind.MOVIE)
		request.recursive shouldBe true
		request.filters shouldBe setOf(ItemFilter.IS_UNPLAYED)
		request.minPremiereDate shouldBe LocalDateTime.of(2024, 12, 12, 20, 41)
		request.sortBy shouldBe listOf(ItemSortBy.COMMUNITY_RATING, ItemSortBy.SORT_NAME)
		request.sortOrder shouldBe listOf(SortOrder.DESCENDING, SortOrder.ASCENDING)
		request.limit shouldBe 10
	}

	test("Rows ask only for the fields and image types the looks show") {
		val request = LookQueries.genre("Comedy", ItemSortBy.DATE_CREATED, parentId = null)

		request.genres shouldBe setOf("Comedy")
		request.fields shouldBe LookQueries.fields
		request.enableImageTypes shouldBe setOf(ImageType.PRIMARY, ImageType.BACKDROP, ImageType.THUMB, ImageType.LOGO)
		request.imageTypeLimit shouldBe 1
		request.enableTotalRecordCount shouldBe false
	}

	test("Hero items include series when the carousel setting does, or inside a library") {
		val library = UUID.randomUUID()

		LookQueries.featured(CarouselSortBy.RELEASE_DATE, includeSeries = false, parentId = null)
			.includeItemTypes shouldBe setOf(BaseItemKind.MOVIE)
		LookQueries.featured(CarouselSortBy.RELEASE_DATE, includeSeries = true, parentId = null)
			.includeItemTypes shouldBe setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)
		LookQueries.featured(CarouselSortBy.RELEASE_DATE, includeSeries = false, parentId = library)
			.includeItemTypes shouldBe setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)
		LookQueries.featured(CarouselSortBy.RELEASE_DATE, includeSeries = false, parentId = null)
			.imageTypes shouldBe setOf(ImageType.BACKDROP)
	}

	test("A series plays its first episode that wasn't watched yet, with everything playback needs") {
		val series = UUID.randomUUID()
		val request = LookQueries.nextEpisode(series)

		request.parentId shouldBe series
		request.includeItemTypes shouldBe setOf(BaseItemKind.EPISODE)
		request.recursive shouldBe true
		request.isMissing shouldBe false
		request.filters shouldBe setOf(ItemFilter.IS_UNPLAYED)
		request.sortBy shouldBe listOf(ItemSortBy.PARENT_INDEX_NUMBER, ItemSortBy.INDEX_NUMBER, ItemSortBy.SORT_NAME)
		request.limit shouldBe 1
		request.fields shouldBe ItemRepository.itemFields
	}

	test("Recently added rows skip playlists, Live TV, collections, books and libraries the user excluded") {
		fun library(name: String, type: CollectionType) = LookLibrary(UUID.randomUUID(), name, type)
		val movies = library("Movies", CollectionType.MOVIES)
		val shows = library("Shows", CollectionType.TVSHOWS)
		val excluded = library("Home videos", CollectionType.HOMEVIDEOS)
		val libraries = listOf(
			movies,
			library("Live TV", CollectionType.LIVETV),
			shows,
			library("Playlists", CollectionType.PLAYLISTS),
			library("Collections", CollectionType.BOXSETS),
			library("Books", CollectionType.BOOKS),
			excluded,
		)

		LookQueries.latestLibraries(libraries, userExcludes = listOf(excluded.id)) shouldBe listOf(movies, shows)
	}
})
