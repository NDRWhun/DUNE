package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.runtime.saveable.SaverScope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookImages
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibraryContent
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.LookRowKind
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.JellyfinImageSource
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import java.time.LocalDateTime
import java.util.UUID

class EmberModelTests : FunSpec({
	val now = LocalDateTime.of(2026, 12, 12, 20, 41)

	fun id(name: String) = UUID.nameUUIDFromBytes(name.toByteArray())
	fun item(name: String, kind: BaseItemKind = BaseItemKind.MOVIE) = LookItem(id = id(name), kind = kind, name = name)
	fun library(name: String, type: CollectionType) = LookLibrary(id(name), name, type)

	val movies = library("Movies", CollectionType.MOVIES)
	val shows = library("Shows", CollectionType.TVSHOWS)
	val liveTv = library("Live TV", CollectionType.LIVETV)

	fun List<EmberShelf>.keys() = map { it.key }

	test("The menu only offers the pages the server has libraries for") {
		emberMenuEntries(emptyList()) shouldBe listOf(EmberMenuEntry.HOME, EmberMenuEntry.MY)
		emberMenuEntries(listOf(movies)) shouldBe listOf(EmberMenuEntry.HOME, EmberMenuEntry.MOVIES, EmberMenuEntry.MY)
		emberMenuEntries(listOf(liveTv, movies, shows)) shouldBe listOf(
			EmberMenuEntry.HOME,
			EmberMenuEntry.SHOWS,
			EmberMenuEntry.MOVIES,
			EmberMenuEntry.LIVE_TV,
			EmberMenuEntry.MY,
		)
	}

	test("Focus can go to every menu item that shows") {
		emberMenuItems(emberMenuEntries(listOf(movies))) shouldBe listOf(
			EmberMenuItem.AVATAR,
			EmberMenuItem.SEARCH,
			EmberMenuItem.HOME,
			EmberMenuItem.MOVIES,
			EmberMenuItem.MY,
			EmberMenuItem.SETTINGS,
		)
		EmberPage.entries.map { it.menuItem } shouldBe listOf(
			EmberMenuItem.HOME,
			EmberMenuItem.SHOWS,
			EmberMenuItem.MOVIES,
			EmberMenuItem.MY,
		)
	}

	test("Coming back to the screen focuses the menu item that opened another screen") {
		val scope = SaverScope { true }
		fun save(focus: EmberFocus) = with(EmberFocus.saver) { scope.save(focus) }

		val fromSearch = EmberFocus().apply { picked = EmberMenuItem.SEARCH }
		val restored = EmberFocus.saver.restore(checkNotNull(save(fromSearch)))
		restored?.returnTo shouldBe EmberMenuItem.SEARCH
		// Still the one to come back to, until focus goes to the rows
		restored?.picked shouldBe EmberMenuItem.SEARCH

		save(EmberFocus()) shouldBe null
		EmberFocus.saver.restore("GONE")?.returnTo shouldBe null
	}

	test("A page the menu doesn't offer falls back to the home page") {
		val entries = emberMenuEntries(listOf(movies))

		emberShownPage(EmberPage.MOVIES, entries) shouldBe EmberPage.MOVIES
		emberShownPage(EmberPage.SHOWS, entries) shouldBe EmberPage.HOME
		emberShownPage(EmberPage.MY, entries) shouldBe EmberPage.MY
		emberPageLibrary(listOf(liveTv, shows, movies), EmberPage.SHOWS) shouldBe shows
		emberPageLibrary(listOf(liveTv, shows, movies), EmberPage.HOME) shouldBe null
	}

	test("The home page has the standard rows, and only the Top 10 rows are ranked") {
		val state = HomeLooksState(
			continueWatching = listOf(item("Resumed")),
			topMovies = listOf(item("Best movie")),
			latest = listOf(LookRow(LookRowKind.LATEST, listOf(item("New")), library = movies)),
			topShows = listOf(item("Best show", BaseItemKind.SERIES)),
		)

		val shelves = state.emberShelves(EmberPage.HOME)
		shelves.keys() shouldBe listOf("CONTINUE_WATCHING", "TOP_MOVIES", "latest:${movies.id}", "TOP_SHOWS")
		shelves.map { (it as EmberItemShelf).ranked } shouldBe listOf(false, true, false, true)
	}

	test("A row shows each title once") {
		val shelf = EmberItemShelf(LookRow(LookRowKind.GENRE, listOf(item("A"), item("B"), item("A")), genre = "Drama"))

		shelf.items.map { it.name } shouldBe listOf("A", "B")
	}

	test("A library page waits for its library, then puts the server rows after its continue watching row") {
		val loading = HomeLooksState(
			libraries = listOf(shows),
			nextUp = listOf(item("Next", BaseItemKind.EPISODE)),
			libraryContent = mapOf(shows.id to LookLibraryContent(loading = true)),
		)
		loading.emberShelves(EmberPage.SHOWS) shouldBe emptyList()
		loading.emberPageStatus(EmberPage.SHOWS, emptyList()) shouldBe EmberPageStatus.LOADING

		val loaded = loading.copy(
			topShows = listOf(item("Best show", BaseItemKind.SERIES)),
			libraryContent = mapOf(
				shows.id to LookLibraryContent(
					loading = false,
					rows = listOf(
						LookRow(LookRowKind.CONTINUE_WATCHING, listOf(item("Resumed", BaseItemKind.EPISODE))),
						LookRow(LookRowKind.LATEST, listOf(item("New show", BaseItemKind.SERIES)), library = shows),
						LookRow(LookRowKind.GENRE, listOf(item("Funny show", BaseItemKind.SERIES)), genre = "Comedy"),
					),
				),
			),
		)
		loaded.emberShelves(EmberPage.SHOWS).keys() shouldBe listOf(
			"CONTINUE_WATCHING",
			"NEXT_UP",
			"TOP_SHOWS",
			"latest:${shows.id}",
			"genre:Comedy",
		)
	}

	test("A library that failed shows an error, one without titles says so") {
		val failed = HomeLooksState(
			loading = false,
			libraries = listOf(movies),
			topMovies = listOf(item("Best movie")),
			libraryContent = mapOf(movies.id to LookLibraryContent(loading = false, failed = true)),
		)
		failed.emberShelves(EmberPage.MOVIES) shouldBe emptyList()
		failed.emberPageStatus(EmberPage.MOVIES, emptyList()) shouldBe EmberPageStatus.FAILED

		// A library without rows of its own still has the server's Top 10
		val empty = failed.copy(libraryContent = mapOf(movies.id to LookLibraryContent(loading = false)))
		empty.emberShelves(EmberPage.MOVIES).keys() shouldBe listOf("TOP_MOVIES")
		empty.emberPageStatus(EmberPage.MOVIES, emptyList()) shouldBe EmberPageStatus.EMPTY
	}

	test("The home page shows loading, failed and empty states") {
		HomeLooksState(loading = true).emberPageStatus(EmberPage.HOME, emptyList()) shouldBe EmberPageStatus.LOADING
		HomeLooksState(loading = false, failed = true).emberPageStatus(EmberPage.HOME, emptyList()) shouldBe EmberPageStatus.FAILED
		HomeLooksState(loading = false).emberPageStatus(EmberPage.HOME, emptyList()) shouldBe EmberPageStatus.EMPTY
	}

	test("My page has the profile, favorites, continue watching and the libraries") {
		val user = LookUser(UUID.nameUUIDFromBytes("user".toByteArray()), "Robin")
		val state = HomeLooksState(
			user = user,
			libraries = listOf(movies, shows),
			continueWatching = listOf(item("Resumed")),
			nextUp = listOf(item("Next", BaseItemKind.EPISODE)),
			favorites = listOf(item("Loved")),
		)

		val shelves = state.emberShelves(EmberPage.MY)
		shelves.keys() shouldBe listOf(EmberProfileShelf.KEY, "FAVORITES", "CONTINUE_WATCHING", EmberLibraryShelf.KEY)
		(shelves.first() as EmberProfileShelf).user shouldBe user
		shelves.first().itemKeys shouldBe listOf("CHANGE_AVATAR", "SWITCH_USER")
		(shelves.last() as EmberLibraryShelf).libraries shouldBe listOf(movies, shows)
	}

	test("My page shows the profile before anything else has loaded") {
		val loading = HomeLooksState(loading = true)
		val shelves = loading.emberShelves(EmberPage.MY)

		shelves.keys() shouldBe listOf(EmberProfileShelf.KEY)
		loading.emberPageStatus(EmberPage.MY, shelves) shouldBe EmberPageStatus.READY
	}

	test("Only My page has the profile") {
		val state = HomeLooksState(libraries = listOf(movies, shows), continueWatching = listOf(item("Resumed")))

		state.emberShelves(EmberPage.HOME).keys() shouldBe listOf("CONTINUE_WATCHING")
	}

	test("Badges show new episodes or recently added, and the Top 10") {
		val series = item("Series", BaseItemKind.SERIES)
		val newEpisodes = series.copy(dateCreated = now.minusDays(200), dateLastMediaAdded = now.minusDays(1))
		val newMovie = item("Movie").copy(dateCreated = now.minusDays(3))
		val oldMovie = item("Old movie").copy(dateCreated = now.minusDays(60))
		val topTen = setOf(newMovie.id, oldMovie.id)

		emberBadges(newEpisodes, now, topTen) shouldBe listOf(EmberBadge.NEW_EPISODES)
		emberBadges(newMovie, now, topTen) shouldBe listOf(EmberBadge.RECENTLY_ADDED, EmberBadge.TOP_TEN)
		emberBadges(oldMovie, now, topTen) shouldBe listOf(EmberBadge.TOP_TEN)
	}

	test("An episode shows the badges of its series, or none") {
		val series = item("Series", BaseItemKind.SERIES)
			.copy(dateCreated = now.minusDays(200), dateLastMediaAdded = now.minusDays(1))
		val episode = item("Episode", BaseItemKind.EPISODE).copy(seriesId = series.id, dateCreated = now.minusDays(1))

		emberBadges(episode, now, setOf(series.id)) shouldBe emptyList()
		emberBadges(episode, now, setOf(series.id), series) shouldBe listOf(EmberBadge.NEW_EPISODES, EmberBadge.TOP_TEN)

		val source = HomeLooksState(
			continueWatching = listOf(episode),
			topShows = listOf(series),
		).emberBadgeSource()
		source.badges(episode, now) shouldBe listOf(EmberBadge.NEW_EPISODES, EmberBadge.TOP_TEN)
		source.badges(episode.copy(seriesId = null), now) shouldBe emptyList()
	}

	test("The details line has genre, year, length and rating, or the episode for episodes") {
		val movie = item("Movie").copy(genres = listOf("Drama", "Crime"), year = 2025, officialRating = "PG-13")
		val episode = item("Low Water", BaseItemKind.EPISODE).copy(genres = listOf("Drama"), year = 2024, officialRating = "TV-14")

		emberMetaParts(movie, "2h 4m", null) shouldBe listOf("Drama", "2025", "2h 4m", "PG-13")
		emberMetaParts(movie.copy(year = null, officialRating = null), null, null) shouldBe listOf("Drama")
		emberMetaParts(episode, "48m", "S4:E1") shouldBe listOf("S4:E1", "Low Water", "48m", "TV-14")
	}

	test("Back goes to the top, then to the menu, then to the home page, then out") {
		emberBackAction(EmberFocusArea.CONTENT, atTop = false, page = EmberPage.HOME) shouldBe EmberBackAction.TO_TOP
		emberBackAction(EmberFocusArea.CONTENT, atTop = true, page = EmberPage.HOME) shouldBe EmberBackAction.TO_MENU
		emberBackAction(EmberFocusArea.MENU, atTop = true, page = EmberPage.MOVIES) shouldBe EmberBackAction.TO_HOME_PAGE
		emberBackAction(EmberFocusArea.MENU, atTop = false, page = EmberPage.HOME) shouldBe EmberBackAction.EXIT
		emberBackAction(EmberFocusArea.NONE, atTop = true, page = EmberPage.HOME) shouldBe EmberBackAction.TO_MENU
	}

	test("An expanded tile shows the backdrop, else another wide image, else the poster") {
		fun image(type: ImageType) = JellyfinImage(id("Movie"), JellyfinImageSource.ITEM, type, type.name, null, null, null)
		val poster = image(ImageType.PRIMARY)
		val thumb = image(ImageType.THUMB)
		val backdrop = image(ImageType.BACKDROP)
		val movie = item("Movie")

		movie.copy(images = LookImages(poster = poster, landscape = thumb, backdrop = backdrop)).emberWideImage shouldBe backdrop
		movie.copy(images = LookImages(poster = poster, landscape = thumb)).emberWideImage shouldBe thumb
		movie.copy(images = LookImages(poster = poster)).emberWideImage shouldBe poster
		movie.emberWideImage shouldBe null
	}

	test("An expanded tile adds the logo or title, unless it shows a Thumb image") {
		fun image(item: UUID, type: ImageType) = JellyfinImage(item, JellyfinImageSource.ITEM, type, type.name, null, null, null)
		val movie = item("Movie")
		val poster = image(movie.id, ImageType.PRIMARY)
		val thumb = image(movie.id, ImageType.THUMB)
		val backdrop = image(movie.id, ImageType.BACKDROP)

		movie.copy(images = LookImages(poster = poster, landscape = thumb)).emberWideImageShowsTitle shouldBe true
		// The backdrop comes first, and has no title
		movie.copy(images = LookImages(poster = poster, landscape = thumb, backdrop = backdrop)).emberWideImageShowsTitle shouldBe false
		// Without a Thumb image, the wide image of a server item is its backdrop
		movie.copy(images = LookImages(poster = poster, landscape = backdrop, backdrop = backdrop)).emberWideImageShowsTitle shouldBe false
		movie.copy(images = LookImages(poster = poster)).emberWideImageShowsTitle shouldBe false
		movie.emberWideImageShowsTitle shouldBe false

		// An episode without a backdrop shows its still
		val episode = item("Episode", BaseItemKind.EPISODE)
		val still = image(episode.id, ImageType.PRIMARY)
		episode.copy(images = LookImages(primary = still, poster = poster, landscape = still)).emberWideImageShowsTitle shouldBe false
	}

	test("An episode's own picture is a still, not a poster") {
		fun image(item: UUID, source: JellyfinImageSource) =
			JellyfinImage(item, source, ImageType.PRIMARY, item.toString(), null, null, null)
		val series = item("Series", BaseItemKind.SERIES)
		val episode = item("Episode", BaseItemKind.EPISODE).copy(seriesId = series.id)
		val seriesPoster = image(series.id, JellyfinImageSource.SERIES)
		val still = image(episode.id, JellyfinImageSource.ITEM)

		episode.copy(images = LookImages(primary = still, poster = seriesPoster)).emberPoster shouldBe seriesPoster
		// The series has no poster
		episode.copy(images = LookImages(primary = still, poster = still)).emberPoster shouldBe null
		episode.emberPoster shouldBe null

		val moviePoster = image(id("Movie"), JellyfinImageSource.ITEM)
		item("Movie").copy(images = LookImages(primary = moviePoster, poster = moviePoster)).emberPoster shouldBe moviePoster
	}

	test("A picture wider than tall is not a poster") {
		fun primary(item: UUID, aspectRatio: Float?) =
			JellyfinImage(item, JellyfinImageSource.ITEM, ImageType.PRIMARY, item.toString(), null, aspectRatio, null)

		// A home video without a poster has a frame of it as its primary image
		val video = item("Home video", BaseItemKind.VIDEO)
		val frame = primary(video.id, 16f / 9)
		video.copy(images = LookImages(primary = frame, poster = frame, landscape = frame)).emberPoster shouldBe null

		val movie = item("Movie")
		val poster = primary(movie.id, 2f / 3)
		movie.copy(images = LookImages(primary = poster, poster = poster)).emberPoster shouldBe poster
		// Without its aspect ratio, a primary image counts as a poster
		val unknown = primary(movie.id, null)
		movie.copy(images = LookImages(primary = unknown, poster = unknown)).emberPoster shouldBe unknown
	}

	test("The rank 10 gets a wider box than the single digits") {
		emberNumeralWidth(1) shouldBe EmberDimens.NumeralWidth
		emberNumeralWidth(9) shouldBe EmberDimens.NumeralWidth
		emberNumeralWidth(10) shouldBe EmberDimens.NumeralWideWidth
	}
})
