package org.jellyfin.androidtv.servertest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import org.jellyfin.androidtv.data.model.DataRefreshService
import org.jellyfin.androidtv.data.repository.ItemMutationRepositoryImpl
import org.jellyfin.androidtv.data.repository.UserViewsRepositoryImpl
import org.jellyfin.androidtv.ui.browsing.BrowsingUtils
import org.jellyfin.androidtv.util.ImageHelper
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.CollectionType

/**
 * The home screen rows and item details, with the app's repositories and request builders.
 */
class ServerBrowsingTests : FunSpec({
	val httpClient = ServerTestEnvironment.httpClient
	lateinit var setup: ServerTestSetup
	lateinit var api: ApiClient
	lateinit var imageHelper: ImageHelper
	lateinit var views: Collection<BaseItemDto>

	fun library(collectionType: CollectionType) = views.single { view -> view.collectionType == collectionType }

	suspend fun shouldLoadImage(url: String) {
		LegacySignInGuard.check(url).shouldBeEmpty()
		httpClient.get(url).use { response ->
			response.code shouldBe 200
			response.header("Content-Type").orEmpty() shouldStartWith "image/"
		}
	}

	beforeSpec {
		setup = ServerTestEnvironment.setUp()
		api = ServerTestEnvironment.createUserApi()
		// The image addresses used here do not read the preferences or the screen size
		imageHelper = ImageHelper(api, mockk(), mockk())
		views = UserViewsRepositoryImpl(api).views.first()
	}

	test("The libraries on the home screen") {
		views.map { view -> view.collectionType } shouldContainAll listOf(CollectionType.MOVIES, CollectionType.TVSHOWS)
	}

	test("A movie with its poster and similar items, and the latest movies row") {
		val movie by api.libraryApi.getItem(setup.movieA)
		movie.id shouldBe setup.movieA
		// Without metadata providers the server keeps the folder name, with the year
		movie.name.shouldNotBeNull() shouldStartWith "Test Movie A"
		movie.mediaSources.shouldNotBeNull() shouldHaveSize 1

		// The details screen asks for these too
		api.libraryApi.getSpecialFeatures(movie.id)
		api.libraryApi.getSimilarItems(BrowsingUtils.createSimilarItemsRequest(movie.id))

		shouldLoadImage(
			imageHelper.getPrimaryImageUrl(movie, preferParentThumb = false, fillWidth = 200, fillHeight = 300)
				.shouldNotBeNull()
		)

		val latestRequest = BrowsingUtils.createLatestMediaRequest(library(CollectionType.MOVIES).id)
		val latest by api.libraryApi.getLatestMedia(latestRequest)
		latest.map { item -> item.id } shouldContainAll listOf(setup.movieA, setup.movieB)
	}

	test("A series with its season and episodes, and Next Up after watching an episode") {
		val seasons by api.showApi.getSeasons(BrowsingUtils.createSeasonsRequest(setup.series))
		val season = seasons.items.single()
		season.indexNumber shouldBe 1

		// The season card shows the series poster
		shouldLoadImage(
			imageHelper.getPrimaryImageUrl(season, preferParentThumb = false, fillWidth = 200, fillHeight = 300)
				.shouldNotBeNull()
		)

		val episodes by api.libraryApi.getItems(BrowsingUtils.createNextEpisodesRequest(season.id, 0))
		val sortedEpisodes = episodes.items.sortedBy { episode -> episode.indexNumber }
		sortedEpisodes.map { episode -> episode.indexNumber } shouldBe listOf(1, 2, 3)

		val userData = ItemMutationRepositoryImpl(api, DataRefreshService()).setPlayed(sortedEpisodes[0].id, true)
		userData.played shouldBe true

		val nextUpRequest = BrowsingUtils.createGetNextUpRequest(library(CollectionType.TVSHOWS).id)
		val nextUp by api.showApi.getNextUp(nextUpRequest)
		nextUp.items.map { episode -> episode.id } shouldContain sortedEpisodes[1].id
	}

	test("No request signed in the way servers before Jellyfin 12 accepted") {
		LegacySignInGuard.findings.shouldBeEmpty()
	}
})
