package org.jellyfin.androidtv.ui.home.looks.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.io.IOException
import java.util.UUID

private val movies = LookLibrary(UUID.nameUUIDFromBytes("movies".toByteArray()), "Movies", CollectionType.MOVIES)
private val shows = LookLibrary(UUID.nameUUIDFromBytes("shows".toByteArray()), "Shows", CollectionType.TVSHOWS)
private val liveTv = LookLibrary(UUID.nameUUIDFromBytes("live tv".toByteArray()), "Live TV", CollectionType.LIVETV)

private fun items(vararg names: String) = names.map { name ->
	LookItem(id = UUID.nameUUIDFromBytes(name.toByteArray()), kind = BaseItemKind.MOVIE, name = name)
}

/**
 * Returns the items set for each section, or fails the sections in [failing].
 */
private class FakeHomeLooksRepository : HomeLooksRepository {
	val sections = mutableMapOf<String, List<LookItem>>()
	val failing = mutableSetOf<String>()
	var genres = listOf("Comedy", "Action")

	private fun section(name: String): List<LookItem> {
		if (name in failing) throw IOException("$name can't be loaded")
		return sections[name].orEmpty()
	}

	private fun UUID?.suffix() = if (this == null) "" else " in $this"

	override fun currentUser() = LookUser(UUID.nameUUIDFromBytes("user".toByteArray()), "Robin")
	override fun showClock() = true
	override fun enabledGenres() = genres

	override suspend fun libraries(): List<LookLibrary> {
		if ("libraries" in failing) throw IOException("libraries can't be loaded")
		return listOf(movies, shows, liveTv)
	}

	override fun latestLibraries(libraries: List<LookLibrary>) = LookQueries.latestLibraries(libraries, emptyList())
	override suspend fun featured(parentId: UUID?) = section("featured" + parentId.suffix())
	override suspend fun continueWatching(parentId: UUID?) = section("continue watching" + parentId.suffix())
	override suspend fun nextUp() = section("next up")
	override suspend fun latest(parentId: UUID?) = section("latest" + parentId.suffix())
	override suspend fun topTen(kind: BaseItemKind) = section("top $kind")
	override suspend fun genre(name: String, parentId: UUID?) = section(name + parentId.suffix())
	override suspend fun recommended() = section("recommended")
	override suspend fun favorites() = section("favorites")
	override fun baseItem(id: UUID): BaseItemDto? = null
	override suspend fun itemToPlay(id: UUID): BaseItemDto? = null

	override suspend fun setFavorite(id: UUID, favorite: Boolean) {
		if ("favorite" in failing) throw IOException("favorite can't be saved")
	}
}

private fun FakeHomeLooksRepository.fillEverySection() {
	sections["featured"] = items("Hero")
	sections["continue watching"] = items("Resumed")
	sections["next up"] = items("Next")
	sections["latest in ${movies.id}"] = items("New movie")
	sections["latest in ${shows.id}"] = items("New show")
	sections["top ${BaseItemKind.MOVIE}"] = items("Top movie")
	sections["top ${BaseItemKind.SERIES}"] = items("Top show")
	sections["Comedy"] = items("Funny")
	sections["recommended"] = items("Similar")
	sections["favorites"] = items("Loved")
}

class HomeLooksLoaderTests : FunSpec({
	test("Every section is loaded, without empty rows and without a recently added row for Live TV") {
		val repository = FakeHomeLooksRepository().apply { fillEverySection() }
		val state = MutableStateFlow(HomeLooksState())

		HomeLooksLoader(repository, state).loadAll() shouldBe true

		with(state.value) {
			loading shouldBe false
			failed shouldBe false
			user?.name shouldBe "Robin"
			libraries shouldBe listOf(movies, shows, liveTv)
			hasLiveTv shouldBe true
			featured shouldBe items("Hero")
			continueWatching shouldBe items("Resumed")
			nextUp shouldBe items("Next")
			topMovies shouldBe items("Top movie")
			topShows shouldBe items("Top show")
			latest.map { it.library } shouldBe listOf(movies, shows)
			latest.map { it.items } shouldBe listOf(items("New movie"), items("New show"))
			// The Action row has no items
			genres.map { it.genre } shouldBe listOf("Comedy")
			recommended shouldBe items("Similar")
			favorites shouldBe items("Loved")
		}
	}

	test("A section that fails to reload keeps what it showed") {
		val repository = FakeHomeLooksRepository().apply { fillEverySection() }
		val state = MutableStateFlow(HomeLooksState())
		val loader = HomeLooksLoader(repository, state)
		loader.loadAll()

		repository.sections["next up"] = items("Next 2")
		repository.sections["latest in ${shows.id}"] = items("New show 2")
		repository.failing += setOf("featured", "latest in ${movies.id}", "Comedy")
		loader.loadAll() shouldBe true

		with(state.value) {
			failed shouldBe false
			featured shouldBe items("Hero")
			nextUp shouldBe items("Next 2")
			latest.map { it.items } shouldBe listOf(items("New movie"), items("New show 2"))
			genres.map { it.items } shouldBe listOf(items("Funny"))
		}
	}

	test("The state is failed when nothing could be loaded") {
		val repository = FakeHomeLooksRepository()
		repository.failing += setOf(
			"libraries", "featured", "continue watching", "next up", "favorites", "top ${BaseItemKind.MOVIE}",
			"top ${BaseItemKind.SERIES}", "Comedy", "Action", "recommended",
		)
		val state = MutableStateFlow(HomeLooksState())

		HomeLooksLoader(repository, state).loadAll() shouldBe false

		state.value.loading shouldBe false
		state.value.failed shouldBe true
	}

	test("The state isn't failed while it still shows what loaded before") {
		val repository = FakeHomeLooksRepository().apply { fillEverySection() }
		val state = MutableStateFlow(HomeLooksState())
		val loader = HomeLooksLoader(repository, state)
		loader.loadAll()

		repository.failing += setOf(
			"libraries", "featured", "continue watching", "next up", "favorites", "top ${BaseItemKind.MOVIE}",
			"top ${BaseItemKind.SERIES}", "Comedy", "Action", "recommended",
		)
		loader.loadAll() shouldBe false

		state.value.failed shouldBe false
		state.value.nextUp shouldBe items("Next")
	}

	test("Only the personal rows reload after watching something") {
		val repository = FakeHomeLooksRepository().apply { fillEverySection() }
		val state = MutableStateFlow(HomeLooksState())
		val loader = HomeLooksLoader(repository, state)
		loader.loadAll()

		repository.sections["continue watching"] = items("Resumed 2")
		repository.sections["top ${BaseItemKind.MOVIE}"] = items("Top movie 2")
		loader.loadPersonal() shouldBe true

		state.value.continueWatching shouldBe items("Resumed 2")
		state.value.topMovies shouldBe items("Top movie")
	}

	test("A library gets its own hero and rows") {
		val repository = FakeHomeLooksRepository()
		repository.sections["featured in ${movies.id}"] = items("Movie hero")
		repository.sections["continue watching in ${movies.id}"] = items("Resumed movie")
		repository.sections["latest in ${movies.id}"] = items("New movie")
		repository.sections["Action in ${movies.id}"] = items("Chase")
		val state = MutableStateFlow(HomeLooksState())

		HomeLooksLoader(repository, state).loadLibrary(movies)

		val content = state.value.libraryContent.getValue(movies.id)
		content.loading shouldBe false
		content.featured shouldBe items("Movie hero")
		content.rows.map { it.kind } shouldBe listOf(LookRowKind.CONTINUE_WATCHING, LookRowKind.LATEST, LookRowKind.GENRE)
		content.rows.last().genre shouldBe "Action"
		state.value.libraryContent.keys shouldBe setOf(movies.id)
	}

	test("Libraries without anything to show get no rows") {
		val repository = FakeHomeLooksRepository().apply { genres = emptyList() }
		val state = MutableStateFlow(HomeLooksState())

		HomeLooksLoader(repository, state).loadLibrary(shows) shouldBe true

		with(state.value.libraryContent.getValue(shows.id)) {
			rows.shouldBeEmpty()
			failed shouldBe false
		}
	}

	test("A library that can't be loaded is failed until it loads") {
		val repository = FakeHomeLooksRepository()
		repository.failing += listOf("featured", "continue watching", "latest", "Comedy", "Action").map { "$it in ${movies.id}" }
		val state = MutableStateFlow(HomeLooksState())
		val loader = HomeLooksLoader(repository, state)

		loader.loadLibrary(movies) shouldBe false

		with(state.value.libraryContent.getValue(movies.id)) {
			loading shouldBe false
			failed shouldBe true
		}

		repository.failing.clear()
		repository.sections["latest in ${movies.id}"] = items("New movie")
		loader.loadLibrary(movies) shouldBe true

		with(state.value.libraryContent.getValue(movies.id)) {
			failed shouldBe false
			rows.map { it.items } shouldBe listOf(items("New movie"))
		}
	}

	test("A new favorite shows everywhere and the favorites row reloads") {
		val repository = FakeHomeLooksRepository().apply { fillEverySection() }
		repository.sections["Comedy"] = items("Funny", "Hero")
		repository.sections["featured in ${movies.id}"] = items("Hero")
		val state = MutableStateFlow(HomeLooksState())
		val loader = HomeLooksLoader(repository, state)
		loader.loadAll()
		loader.loadLibrary(movies)

		repository.sections["favorites"] = items("Loved", "Hero")
		loader.setFavorite(state.value.featured.single(), favorite = true) shouldBe true

		with(state.value) {
			featured.single().favorite shouldBe true
			genres.single().items.map { it.favorite } shouldBe listOf(false, true)
			libraryContent.getValue(movies.id).featured.single().favorite shouldBe true
			continueWatching.single().favorite shouldBe false
			favorites.map { it.name } shouldBe listOf("Loved", "Hero")
		}
	}

	test("A favorite that can't be saved changes nothing") {
		val repository = FakeHomeLooksRepository().apply { fillEverySection() }
		val state = MutableStateFlow(HomeLooksState())
		val loader = HomeLooksLoader(repository, state)
		loader.loadAll()
		val before = state.value

		repository.failing += "favorite"
		loader.setFavorite(before.featured.single(), favorite = true) shouldBe false

		state.value shouldBe before
	}

	test("A library section that fails to reload keeps what it showed") {
		val repository = FakeHomeLooksRepository()
		repository.sections["featured in ${movies.id}"] = items("Movie hero")
		repository.sections["continue watching in ${movies.id}"] = items("Resumed movie")
		repository.sections["latest in ${movies.id}"] = items("New movie")
		repository.sections["Comedy in ${movies.id}"] = items("Funny movie")
		val state = MutableStateFlow(HomeLooksState())
		val loader = HomeLooksLoader(repository, state)
		loader.loadLibrary(movies)

		repository.sections["continue watching in ${movies.id}"] = items("Resumed movie 2")
		repository.failing += setOf("featured in ${movies.id}", "latest in ${movies.id}")
		loader.loadLibrary(movies) shouldBe true

		with(state.value.libraryContent.getValue(movies.id)) {
			failed shouldBe false
			featured shouldBe items("Movie hero")
			rows.map { it.items } shouldBe listOf(items("Resumed movie 2"), items("New movie"), items("Funny movie"))
		}

		// When nothing reloads, the library keeps showing what it loaded before
		repository.failing += setOf("continue watching in ${movies.id}", "Comedy in ${movies.id}", "Action in ${movies.id}")
		loader.loadLibrary(movies) shouldBe false

		with(state.value.libraryContent.getValue(movies.id)) {
			failed shouldBe false
			featured shouldBe items("Movie hero")
			rows.map { it.items } shouldBe listOf(items("Resumed movie 2"), items("New movie"), items("Funny movie"))
		}
	}
})
