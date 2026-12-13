package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreviewMemory
import java.util.UUID
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The data of the home looks, the same for every look. The home screen calls [start] when it shows and [stop]
 * when it hides, so nothing loads while another screen is open.
 */
class HomeLooksViewModel(
	private val repository: HomeLooksRepository,
) : ViewModel() {
	private companion object {
		/**
		 * After this time everything reloads when the home screen shows again. Before it, only the rows that
		 * change by watching something reload.
		 */
		private val FULL_RELOAD_AFTER = 5.minutes
	}

	private val _state = MutableStateFlow(HomeLooksState())
	val state: StateFlow<HomeLooksState> = _state.asStateFlow()

	/**
	 * The titles without a video preview, kept while the home screen lives, also when it pauses.
	 */
	val previewMemory = LookPreviewMemory()

	private val loader = HomeLooksLoader(repository, _state)

	private var homeJob: Job? = null
	private var lastFullLoad: TimeMark? = null

	private var libraryJob: Job? = null
	private var libraryJobId: UUID? = null
	private val libraryLoads = mutableMapOf<UUID, TimeMark>()

	/**
	 * The library the look showed last with [loadLibrary].
	 */
	private var shownLibrary: LookLibrary? = null

	/**
	 * Loads the home screen: everything on the first start and when the data is old, otherwise only the rows
	 * that change by watching something.
	 */
	fun start() {
		loader.refreshUser()
		resumeLibrary()
		if (homeJob?.isActive == true) return

		val full = lastFullLoad.isOlderThan(FULL_RELOAD_AFTER) || _state.value.failed
		homeJob = viewModelScope.launch {
			if (full) {
				if (loader.loadAll()) lastFullLoad = TimeSource.Monotonic.markNow()
			} else {
				loader.loadPersonal()
			}
		}
	}

	/**
	 * Stops loading, for when the home screen hides.
	 */
	fun stop() {
		homeJob?.cancel()
		homeJob = null
		libraryJob?.cancel()
		libraryJob = null
		libraryJobId = null
	}

	/**
	 * Reloads everything now, the library the look shows included.
	 */
	fun retry() {
		invalidate()
		homeJob?.cancel()
		homeJob = null
		start()
	}

	/**
	 * Makes the next [start] reload everything, for example after the settings were opened.
	 */
	fun invalidate() {
		lastFullLoad = null
		libraryLoads.clear()
	}

	/**
	 * Loads the hero and rows of one library into [HomeLooksState.libraryContent], unless they are recent.
	 */
	fun loadLibrary(library: LookLibrary) {
		shownLibrary = library
		if (libraryJobId == library.id && libraryJob?.isActive == true) return

		val content = _state.value.libraryContent[library.id]
		val recent = content != null && !content.loading && !content.failed &&
			!libraryLoads[library.id].isOlderThan(FULL_RELOAD_AFTER)
		if (recent) return

		libraryJob?.cancel()
		libraryJobId = library.id
		libraryJob = viewModelScope.launch {
			// A failed load isn't recent, the next request tries again
			if (loader.loadLibrary(library)) libraryLoads[library.id] = TimeSource.Monotonic.markNow()
		}
	}

	/**
	 * Loads the library the look shows again when its load stopped with the home screen, failed, or was
	 * invalidated by [invalidate] or [retry].
	 */
	private fun resumeLibrary() {
		val library = shownLibrary ?: return
		val content = _state.value.libraryContent[library.id]
		val unfinished = content == null || content.loading || content.failed
		if (unfinished || library.id !in libraryLoads) loadLibrary(library)
	}

	/**
	 * Adds an item to the favorites or removes it, see [HomeLooksLoader.setFavorite]. It goes on when the home
	 * screen hides. Returns false when it couldn't be saved.
	 */
	suspend fun setFavorite(item: LookItem, favorite: Boolean) =
		viewModelScope.async { loader.setFavorite(item, favorite) }.await()

	/**
	 * The server item of a loaded item or library, to open it with the existing screens.
	 */
	fun baseItem(id: UUID) = repository.baseItem(id)

	/**
	 * The full server item to play for an item, see [HomeLooksRepository.itemToPlay].
	 */
	suspend fun itemToPlay(id: UUID) = repository.itemToPlay(id)

	private fun TimeMark?.isOlderThan(duration: kotlin.time.Duration) = this == null || elapsedNow() > duration
}
