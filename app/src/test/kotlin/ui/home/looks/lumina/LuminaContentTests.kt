package org.jellyfin.androidtv.ui.home.looks.lumina

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibraryContent
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.LookRowKind
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.util.UUID

class LuminaContentTests : FunSpec({
	val now = LocalDateTime.of(2026, 12, 12, 20, 41)

	fun id(name: String): UUID = UUID.nameUUIDFromBytes(name.toByteArray())

	fun item(name: String, kind: BaseItemKind = BaseItemKind.MOVIE) = LookItem(id = id(name), kind = kind, name = name)

	fun library(name: String, collectionType: CollectionType?) =
		LookLibrary(id = id("library $name"), name = name, collectionType = collectionType)

	test("Movie and series libraries get tabs, at most three") {
		val movies = library("Movies", CollectionType.MOVIES)
		val shows = library("Shows", CollectionType.TVSHOWS)
		val music = library("Music", CollectionType.MUSIC)
		val live = library("Live TV", CollectionType.LIVETV)
		val kids = library("Kids", CollectionType.MOVIES)
		val anime = library("Anime", CollectionType.TVSHOWS)

		luminaTabLibraries(listOf(music, movies, live, shows, kids, anime)) shouldBe listOf(movies, shows, kids)
		luminaTabLibraries(listOf(music, live)) shouldBe emptyList()
	}

	test("For you shows what to watch next first and leaves out empty rows") {
		val state = HomeLooksState(
			continueWatching = listOf(item("Resumed")),
			recommended = listOf(item("Suggested")),
			latest = listOf(LookRow(LookRowKind.LATEST, listOf(item("New")))),
			favorites = listOf(item("Saved")),
			genres = listOf(LookRow(LookRowKind.GENRE, listOf(item("Funny")), genre = "Comedy")),
		)

		state.luminaForYouRows().map { it.kind } shouldBe listOf(
			LookRowKind.CONTINUE_WATCHING,
			LookRowKind.RECOMMENDED,
			LookRowKind.LATEST,
			LookRowKind.FAVORITES,
			LookRowKind.GENRE,
		)
	}

	test("Rows and items that show up twice are left out") {
		val state = HomeLooksState(
			continueWatching = listOf(item("Resumed"), item("Resumed"), item("Other")),
			genres = listOf(
				LookRow(LookRowKind.GENRE, listOf(item("Funny")), genre = "Comedy"),
				LookRow(LookRowKind.GENRE, listOf(item("Funnier")), genre = "Comedy"),
			),
		)

		val rows = state.luminaForYouRows()
		rows.map { it.key } shouldBe listOf(LookRowKind.CONTINUE_WATCHING.name, "genre:Comedy")
		rows.first().items.map { it.name } shouldBe listOf("Resumed", "Other")
	}

	test("A library tab shows the content of its library, and loads while it has none") {
		val movies = library("Movies", CollectionType.MOVIES)
		val shows = library("Shows", CollectionType.TVSHOWS)
		val state = HomeLooksState(
			loading = false,
			featured = listOf(item("Everywhere")),
			libraryContent = mapOf(
				movies.id to LookLibraryContent(
					loading = false,
					featured = listOf(item("Only movies")),
					rows = listOf(LookRow(LookRowKind.LATEST, listOf(item("New movie")), library = movies)),
				),
			),
		)

		state.luminaContent(null).featured.map { it.name } shouldBe listOf("Everywhere")
		state.luminaContent(null).loading shouldBe false

		val moviesContent = state.luminaContent(movies)
		moviesContent.featured.map { it.name } shouldBe listOf("Only movies")
		moviesContent.rows.map { it.kind } shouldBe listOf(LookRowKind.LATEST)
		moviesContent.loading shouldBe false

		val showsContent = state.luminaContent(shows)
		showsContent.featured shouldBe emptyList()
		showsContent.loading shouldBe true
		showsContent.failed shouldBe false
	}

	test("Continuing series show the days new episodes come out") {
		val series = item("Weekly", BaseItemKind.SERIES).copy(
			isContinuing = true,
			airDays = listOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
			dateLastMediaAdded = now.minusDays(1),
		)

		luminaHeroStatus(series, now) shouldBe LuminaStatus.NewEpisodeEvery(listOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
	}

	test("Series with an episode from the last 7 days have new episodes") {
		val series = item("Binge", BaseItemKind.SERIES)

		luminaHeroStatus(series.copy(dateLastMediaAdded = now.minusDays(6)), now) shouldBe LuminaStatus.NewEpisodes
		luminaHeroStatus(series.copy(dateLastMediaAdded = now.minusDays(8)), now) shouldBe null
		// Without air days a continuing series can't say when episodes come out
		luminaHeroStatus(series.copy(isContinuing = true, dateLastMediaAdded = now.minusDays(2)), now) shouldBe
			LuminaStatus.NewEpisodes
	}

	test("Movies from the last 14 days are new") {
		luminaHeroStatus(item("Fresh").copy(dateCreated = now.minusDays(13)), now) shouldBe LuminaStatus.NewMovie
		luminaHeroStatus(item("Older").copy(dateCreated = now.minusDays(15)), now) shouldBe null
		luminaHeroStatus(item("Unknown"), now) shouldBe null
	}

	test("Tiles show a badge for new series, episodes and movies that weren't started") {
		val series = item("Series", BaseItemKind.SERIES)
		luminaTileBadge(series.copy(dateLastMediaAdded = now.minusDays(10)), now) shouldBe LuminaBadge.NEW_EPISODE
		luminaTileBadge(series.copy(dateLastMediaAdded = now.minusDays(20)), now) shouldBe null

		val episode = item("Episode", BaseItemKind.EPISODE).copy(dateCreated = now.minusDays(2))
		luminaTileBadge(episode, now) shouldBe LuminaBadge.NEW_EPISODE
		luminaTileBadge(episode.copy(progress = 0.4f), now) shouldBe null

		val movie = item("Movie").copy(dateCreated = now.minusDays(2))
		luminaTileBadge(movie, now) shouldBe LuminaBadge.NEW_MOVIE
		luminaTileBadge(movie.copy(played = true), now) shouldBe null
		luminaTileBadge(item("Album", BaseItemKind.MUSIC_ALBUM).copy(dateCreated = now.minusDays(2)), now) shouldBe null
	}

	test("The hero names the library of the tab, or the only library of the item's kind") {
		val movies = library("Movies", CollectionType.MOVIES)
		val kids = library("Kids", CollectionType.MOVIES)
		val shows = library("Shows", CollectionType.TVSHOWS)
		val libraries = listOf(movies, kids, shows)

		luminaHeroLibrary(item("Movie"), libraries, shown = kids) shouldBe kids
		luminaHeroLibrary(item("Series", BaseItemKind.SERIES), libraries, shown = null) shouldBe shows
		luminaHeroLibrary(item("Episode", BaseItemKind.EPISODE), libraries, shown = null) shouldBe shows
		// Two movie libraries: the movie could be in either
		luminaHeroLibrary(item("Movie"), libraries, shown = null) shouldBe null
		luminaHeroLibrary(item("Movie"), listOf(movies, shows), shown = null) shouldBe movies
	}

	test("The hero loads the next items ahead, wrapping around") {
		val items = listOf("A", "B", "C", "D", "E")

		luminaUpcoming(items, active = 0, count = 2) shouldBe listOf("B", "C")
		luminaUpcoming(items, active = 4, count = 2) shouldBe listOf("A", "B")
		luminaUpcoming(listOf("A", "B"), active = 0, count = 2) shouldBe listOf("B")
		luminaUpcoming(listOf("A"), active = 0, count = 2) shouldBe emptyList()
	}
})
