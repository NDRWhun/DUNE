package org.jellyfin.androidtv.ui.home.looks.shared

import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.JellyfinImageSource
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Made-up home screen data for the screenshot tests. The titles are invented and every image is drawn by
 * [SampleLookImageSource], so nothing is loaded from a server.
 */
object SampleLookData {
	/**
	 * Saturday 12 December 2026, 20:41 (UTC). Screenshots show this time and "new" badges count from it.
	 */
	val clock: Clock = Clock.fixed(Instant.parse("2026-12-12T20:41:00Z"), ZoneOffset.UTC)
	val now: LocalDateTime = LocalDateTime.now(clock)

	/**
	 * An image tag that makes [SampleLookImageSource] fail, to show what a look does without the image.
	 */
	const val BROKEN_IMAGE = "broken"

	val user = LookUser(
		id = id("user"),
		name = "Robin",
		avatar = image(id("user"), ImageType.PRIMARY, "R"),
	)

	val moviesLibrary = library("Movies", CollectionType.MOVIES)
	val showsLibrary = library("Shows", CollectionType.TVSHOWS)
	val kidsLibrary = library("Kids", CollectionType.MOVIES)
	val liveTvLibrary = library("Live TV", CollectionType.LIVETV)
	val libraries = listOf(moviesLibrary, showsLibrary, kidsLibrary, liveTvLibrary)

	val movies = listOf(
		movie("Quiet Engines", 2026, "Science Fiction", 140, "PG-13", 8.4f, addedDaysAgo = 3),
		movie("The Glass Orchard", 2025, "Drama", 124, "PG-13", 8.1f, addedDaysAgo = 9),
		movie("Saltwater Kings", 2025, "Adventure", 131, "PG-13", 7.9f, addedDaysAgo = 40),
		movie("Ninth Meridian", 2026, "Mystery", 122, "PG-13", 7.8f, addedDaysAgo = 2),
		movie("The Lantern Keepers", 2024, "Fantasy", 119, "PG", 7.6f, addedDaysAgo = 75),
		movie("Wild Clockwork", 2025, "Animation", 94, "G", 7.5f, addedDaysAgo = 20),
		movie("Copper Valley", 2024, "Western", 112, "R", 7.4f, addedDaysAgo = 120),
		movie("Orbit of Ashes", 2025, "Science Fiction", 135, "PG-13", 7.3f, addedDaysAgo = 33),
		movie("Velvet Static", 2025, "Thriller", 107, "R", 7.2f, addedDaysAgo = 12),
		movie("The Marigold Files", 2024, "Crime", 116, "R", 7.1f, addedDaysAgo = 64),
		movie("Paper Moons", 2025, "Comedy", 98, "PG", 7.0f, addedDaysAgo = 5, logo = false),
		movie("Blue Hour Diner", 2026, "Romance", 104, "PG-13", 6.9f, addedDaysAgo = 1),
	)

	val shows = listOf(
		show(
			"Harbor of Echoes", 2025, "Drama", seasons = 3, rating = "TV-14", communityRating = 8.6f,
			addedDaysAgo = 300, newEpisodeDaysAgo = 1, airDays = listOf(DayOfWeek.FRIDAY),
		),
		show("Frostline", 2026, "Mystery", seasons = 1, rating = "TV-MA", communityRating = 8.2f, addedDaysAgo = 6),
		show(
			"Hollow Pines", 2025, "Horror", seasons = 2, rating = "TV-MA", communityRating = 7.9f,
			addedDaysAgo = 200, newEpisodeDaysAgo = 4, airDays = listOf(DayOfWeek.SUNDAY),
		),
		show("Sundown Protocol", 2024, "Thriller", seasons = 2, rating = "TV-14", communityRating = 7.7f, addedDaysAgo = 90),
		show("Cinder & Sage", 2025, "Comedy", seasons = 3, rating = "TV-PG", communityRating = 7.5f, addedDaysAgo = 150),
		show(
			"A Map of Small Things", 2026, "Family", seasons = 1, rating = "TV-G", communityRating = 7.4f,
			addedDaysAgo = 10, newEpisodeDaysAgo = 3, airDays = listOf(DayOfWeek.WEDNESDAY),
		),
		show("The Tidewatchers", 2024, "Documentary", seasons = 4, rating = "TV-PG", communityRating = 7.2f, addedDaysAgo = 400),
		show(
			"Neon Pilgrims", 2025, "Science Fiction", seasons = 1, rating = "TV-14", communityRating = 7.0f,
			addedDaysAgo = 45, logo = false,
		),
	)

	val continueWatching = listOf(
		episode(shows[0], season = 3, episode = 5, name = "The Weight of Tides", progress = 0.42f),
		movie("Quiet Engines", 2026, "Science Fiction", 140, "PG-13", 8.4f, addedDaysAgo = 3, progress = 0.25f),
		episode(shows[1], season = 1, episode = 3, name = "Whiteout", progress = 0.7f),
		movie("Velvet Static", 2025, "Thriller", 107, "R", 7.2f, addedDaysAgo = 12, progress = 0.1f),
	)

	val nextUp = listOf(
		episode(shows[3], season = 2, episode = 4, name = "Dead Drop"),
		episode(shows[6], season = 4, episode = 1, name = "Low Water"),
		episode(shows[4], season = 3, episode = 7, name = "The Dinner Party"),
		episode(shows[2], season = 2, episode = 6, name = "Lights in the Firs"),
	)

	/**
	 * The default state of a home look: everything loaded.
	 */
	val state = HomeLooksState(
		loading = false,
		user = user,
		libraries = libraries,
		featured = listOf(movies[0], shows[0], movies[3], shows[1], movies[1]),
		continueWatching = continueWatching,
		nextUp = nextUp,
		topMovies = movies.take(LookQueries.TOP_TEN_LIMIT),
		topShows = shows,
		latest = listOf(
			LookRow(LookRowKind.LATEST, movies.sortedBy { it.dateCreated }.reversed(), library = moviesLibrary),
			LookRow(LookRowKind.LATEST, shows.sortedBy { it.dateLastMediaAdded }.reversed(), library = showsLibrary),
			LookRow(LookRowKind.LATEST, listOf(movies[5], movies[10], movies[4]), library = kidsLibrary),
		),
		genres = listOf(
			LookRow(LookRowKind.GENRE, movies.filter { it.genres.contains("Science Fiction") } + shows[7], genre = "Sci-Fi & Fantasy"),
			LookRow(LookRowKind.GENRE, listOf(movies[10], shows[4], movies[11], movies[5]), genre = "Comedy"),
		),
		recommended = listOf(movies[1], shows[2], movies[7], movies[4], shows[5], movies[2], shows[3], movies[8]),
		favorites = listOf(movies[2], shows[0], movies[6], shows[4]),
		libraryContent = mapOf(
			moviesLibrary.id to LookLibraryContent(
				loading = false,
				featured = movies.take(5),
				rows = listOf(
					LookRow(LookRowKind.CONTINUE_WATCHING, continueWatching.filter { it.kind == BaseItemKind.MOVIE }),
					LookRow(LookRowKind.LATEST, movies.sortedBy { it.dateCreated }.reversed(), library = moviesLibrary),
				),
			),
			showsLibrary.id to LookLibraryContent(
				loading = false,
				featured = shows.take(5),
				rows = listOf(
					LookRow(LookRowKind.CONTINUE_WATCHING, continueWatching.filter { it.kind == BaseItemKind.EPISODE }),
					LookRow(LookRowKind.LATEST, shows.sortedBy { it.dateLastMediaAdded }.reversed(), library = showsLibrary),
				),
			),
		),
	)

	/**
	 * The state while the first load is still running.
	 */
	val loadingState = HomeLooksState(loading = true, user = user)

	/**
	 * The state when nothing could be loaded.
	 */
	val failedState = HomeLooksState(loading = false, failed = true, user = user)

	fun id(name: String): UUID = UUID.nameUUIDFromBytes(name.toByteArray())

	/**
	 * A sample image. Its tag is the text [SampleLookImageSource] draws on it.
	 */
	fun image(item: UUID, type: ImageType, text: String) = JellyfinImage(
		item = item,
		source = JellyfinImageSource.ITEM,
		type = type,
		tag = text,
		blurHash = null,
		aspectRatio = null,
		index = null,
	)

	private fun images(id: UUID, title: String, logo: Boolean) = LookImages(
		primary = image(id, ImageType.PRIMARY, title),
		poster = image(id, ImageType.PRIMARY, title),
		landscape = image(id, ImageType.THUMB, title),
		backdrop = image(id, ImageType.BACKDROP, title),
		logo = if (logo) image(id, ImageType.LOGO, title) else null,
	)

	private fun library(name: String, collectionType: CollectionType) = LookLibrary(
		id = id("library $name"),
		name = name,
		collectionType = collectionType,
		image = image(id("library $name"), ImageType.PRIMARY, name),
	)

	@Suppress("LongParameterList")
	private fun movie(
		name: String,
		year: Int,
		genre: String,
		minutes: Int,
		rating: String,
		communityRating: Float,
		addedDaysAgo: Long,
		progress: Float? = null,
		logo: Boolean = true,
	) = LookItem(
		id = id(name),
		kind = BaseItemKind.MOVIE,
		name = name,
		overview = "$name follows a small crew through one long night, where every choice they make pulls the city " +
			"a little further from the morning they were promised.",
		genres = listOf(genre),
		year = year,
		runtime = minutes.minutes,
		officialRating = rating,
		communityRating = communityRating,
		dateCreated = now.minusDays(addedDaysAgo),
		progress = progress,
		images = images(id(name), name, logo),
	)

	@Suppress("LongParameterList")
	private fun show(
		name: String,
		year: Int,
		genre: String,
		seasons: Int,
		rating: String,
		communityRating: Float,
		addedDaysAgo: Long,
		newEpisodeDaysAgo: Long? = null,
		airDays: List<DayOfWeek> = emptyList(),
		logo: Boolean = true,
	) = LookItem(
		id = id(name),
		kind = BaseItemKind.SERIES,
		name = name,
		overview = "In $name, a family of strangers shares a house by the sea and the secrets it keeps, one " +
			"season of storms at a time.",
		genres = listOf(genre),
		year = year,
		officialRating = rating,
		communityRating = communityRating,
		childCount = seasons,
		dateCreated = now.minusDays(addedDaysAgo),
		dateLastMediaAdded = now.minusDays(newEpisodeDaysAgo ?: addedDaysAgo),
		isContinuing = airDays.isNotEmpty(),
		airDays = airDays,
		images = images(id(name), name, logo),
	)

	private fun episode(
		series: LookItem,
		season: Int,
		episode: Int,
		name: String,
		progress: Float? = null,
		runtime: Duration = 48.minutes,
	): LookItem {
		val id = id("${series.name} $season $episode")
		return LookItem(
			id = id,
			kind = BaseItemKind.EPISODE,
			name = name,
			seriesId = series.id,
			seriesName = series.name,
			seasonNumber = season,
			episodeNumber = episode,
			overview = "Episode $episode of season $season of ${series.name}: the tide turns, and an old promise comes due.",
			genres = series.genres,
			year = series.year,
			runtime = runtime,
			officialRating = series.officialRating,
			dateCreated = now.minusDays(2),
			progress = progress,
			images = LookImages(
				primary = image(id, ImageType.PRIMARY, name),
				poster = series.images.poster,
				landscape = image(id, ImageType.THUMB, name),
				backdrop = series.images.backdrop,
				logo = series.images.logo,
			),
		)
	}
}
