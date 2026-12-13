package org.jellyfin.androidtv.ui.home.looks.shared

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import java.util.UUID

/**
 * Loads [HomeLooksState] section by section. Sections load in parallel and each one shows up as soon as it is
 * loaded. A section that fails keeps what it showed before, so a reload never empties the screen.
 */
class HomeLooksLoader(
	private val repository: HomeLooksRepository,
	private val state: MutableStateFlow<HomeLooksState>,
) {
	/**
	 * Loads every section. Returns true when at least one section loaded.
	 */
	suspend fun loadAll(): Boolean = coroutineScope {
		state.update {
			it.copy(
				loading = true,
				failed = false,
				user = repository.currentUser() ?: it.user,
				showClock = repository.showClock(),
			)
		}

		val results = listOf(
			async { loadLibrariesAndLatest() },
			async { loadList("featured", { repository.featured() }) { current, items -> current.copy(featured = items) } },
			async { loadPersonal() },
			async {
				loadList("top movies", { repository.topTen(BaseItemKind.MOVIE) }) { current, items -> current.copy(topMovies = items) }
			},
			async {
				loadList("top shows", { repository.topTen(BaseItemKind.SERIES) }) { current, items -> current.copy(topShows = items) }
			},
			async { loadGenres() },
			async { loadList("recommended", { repository.recommended() }) { current, items -> current.copy(recommended = items) } },
		).awaitAll()

		val loaded = results.any { it }
		state.update { it.copy(loading = false, failed = !loaded && !it.hasContent()) }
		loaded
	}

	/**
	 * Takes the signed-in user again, for changes made on other screens: a new picture from the avatar picker.
	 */
	fun refreshUser() {
		val user = repository.currentUser() ?: return
		state.update { it.copy(user = user) }
	}

	/**
	 * Loads the sections that change by watching something: continue watching, next up and favorites.
	 * Returns true when at least one section loaded.
	 */
	suspend fun loadPersonal(): Boolean = coroutineScope {
		listOf(
			async {
				loadList("continue watching", { repository.continueWatching() }) { current, items ->
					current.copy(continueWatching = items)
				}
			},
			async { loadList("next up", { repository.nextUp() }) { current, items -> current.copy(nextUp = items) } },
			async { loadList("favorites", { repository.favorites() }) { current, items -> current.copy(favorites = items) } },
		).awaitAll().any { it }
	}

	/**
	 * Loads the hero and rows of a single library: continue watching, recently added and the genre rows,
	 * all limited to that library. A section that fails keeps what it showed before. Returns true when at least
	 * one section loaded.
	 */
	suspend fun loadLibrary(library: LookLibrary): Boolean = coroutineScope {
		state.update {
			val content = it.libraryContent[library.id]?.copy(loading = true, failed = false) ?: LookLibraryContent(loading = true)
			it.copy(libraryContent = it.libraryContent + (library.id to content))
		}

		val featured = async { section("featured in ${library.name}") { repository.featured(library.id) } }
		val resume = async { section("continue watching in ${library.name}") { repository.continueWatching(library.id) } }
		val latest = async { section("latest in ${library.name}") { repository.latest(library.id) } }
		val genres = repository.enabledGenres().map { genre ->
			async { genre to section("$genre in ${library.name}") { repository.genre(genre, library.id) } }
		}

		// Each row with its new items, or with null when it failed to load
		val loadedRows = buildList<Pair<LookRow, List<LookItem>?>> {
			add(LookRow(LookRowKind.CONTINUE_WATCHING, emptyList()) to resume.await())
			add(LookRow(LookRowKind.LATEST, emptyList(), library = library) to latest.await())
			genres.awaitAll().forEach { (genre, items) -> add(LookRow(LookRowKind.GENRE, emptyList(), genre = genre) to items) }
		}
		val featuredItems = featured.await()
		val loaded = featuredItems != null || loadedRows.any { (_, items) -> items != null }

		state.update { current ->
			val previous = current.libraryContent[library.id]
			val rows = loadedRows.mapNotNull { (row, items) ->
				if (items != null) row.copy(items = items)
				else previous?.rows?.firstOrNull { it.key == row.key }
			}.filter { it.items.isNotEmpty() }
			val featuredContent = featuredItems ?: previous?.featured.orEmpty()
			val content = LookLibraryContent(
				loading = false,
				failed = !loaded && featuredContent.isEmpty() && rows.isEmpty(),
				featured = featuredContent,
				rows = rows,
			)
			current.copy(libraryContent = current.libraryContent + (library.id to content))
		}
		loaded
	}

	/**
	 * Adds an item to the favorites or removes it. Once the server saved it, the item changes everywhere in the
	 * state and the favorites row reloads. Returns false when it couldn't be saved.
	 */
	suspend fun setFavorite(item: LookItem, favorite: Boolean): Boolean {
		section("favorite ${item.name}") { repository.setFavorite(item.id, favorite) } ?: return false
		state.update { it.withFavorite(item.id, favorite) }
		loadList("favorites", { repository.favorites() }) { current, items -> current.copy(favorites = items) }
		return true
	}

	private suspend fun loadLibrariesAndLatest(): Boolean {
		val libraries = section("libraries") { repository.libraries() } ?: return false
		state.update { it.copy(libraries = libraries) }

		val rows = coroutineScope {
			repository.latestLibraries(libraries).map { library ->
				async {
					val items = section("latest in ${library.name}") { repository.latest(library.id) }
					// Keep the previous row of a library that failed to reload
					if (items == null) state.value.latest.firstOrNull { it.library?.id == library.id }
					else LookRow(LookRowKind.LATEST, items, library = library)
				}
			}.awaitAll()
		}
		state.update { it.copy(latest = rows.filterNotNull().filter { row -> row.items.isNotEmpty() }) }
		return true
	}

	private suspend fun loadGenres(): Boolean {
		val genres = repository.enabledGenres()
		if (genres.isEmpty()) {
			state.update { it.copy(genres = emptyList()) }
			return true
		}

		val results = coroutineScope {
			genres.map { genre ->
				async { genre to section("genre $genre") { repository.genre(genre) } }
			}.awaitAll()
		}
		if (results.all { (_, items) -> items == null }) return false

		val rows = results.mapNotNull { (genre, items) ->
			// Keep the previous row of a genre that failed to reload
			if (items == null) state.value.genres.firstOrNull { it.genre == genre }
			else LookRow(LookRowKind.GENRE, items, genre = genre)
		}.filter { it.items.isNotEmpty() }
		state.update { it.copy(genres = rows) }
		return true
	}

	private suspend fun loadList(
		name: String,
		load: suspend () -> List<LookItem>,
		apply: (HomeLooksState, List<LookItem>) -> HomeLooksState,
	): Boolean {
		val items = section(name, load) ?: return false
		state.update { apply(it, items) }
		return true
	}

	private suspend fun <T> section(name: String, load: suspend () -> T): T? = try {
		load()
	} catch (err: CancellationException) {
		throw err
	} catch (@Suppress("TooGenericExceptionCaught") err: Exception) {
		Timber.w(err, "Unable to load %s for the home screen", name)
		null
	}
}

/**
 * The state with [LookItem.favorite] of one item changed everywhere it shows.
 */
fun HomeLooksState.withFavorite(id: UUID, favorite: Boolean): HomeLooksState {
	fun List<LookItem>.update() = if (none { it.id == id }) this else map { if (it.id == id) it.copy(favorite = favorite) else it }
	fun List<LookRow>.updateRows() = map { row -> row.copy(items = row.items.update()) }

	return copy(
		featured = featured.update(),
		continueWatching = continueWatching.update(),
		nextUp = nextUp.update(),
		topMovies = topMovies.update(),
		topShows = topShows.update(),
		latest = latest.updateRows(),
		genres = genres.updateRows(),
		recommended = recommended.update(),
		favorites = favorites.update(),
		libraryContent = libraryContent.mapValues { (_, content) ->
			content.copy(featured = content.featured.update(), rows = content.rows.updateRows())
		},
	)
}

/**
 * Whether the state has anything to show.
 */
fun HomeLooksState.hasContent() = listOf(featured, continueWatching, nextUp, topMovies, topShows, recommended, favorites)
	.any { it.isNotEmpty() } || latest.isNotEmpty() || genres.isNotEmpty()
