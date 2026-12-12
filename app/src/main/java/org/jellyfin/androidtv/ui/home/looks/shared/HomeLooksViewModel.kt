package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

	private val loader = HomeLooksLoader(repository, _state)

	private var homeJob: Job? = null
	private var lastFullLoad: TimeMark? = null

	private var libraryJob: Job? = null
	private var libraryJobId: UUID? = null
	private val libraryLoads = mutableMapOf<UUID, TimeMark>()

	/**
	 * Loads the home screen: everything on the first start and when the data is old, otherwise only the rows
	 * that change by watching something.
	 */
	fun start() {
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
	 * Reloads everything now.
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
		if (libraryJobId == library.id && libraryJob?.isActive == true) return

		val content = _state.value.libraryContent[library.id]
		if (content != null && !content.loading && !libraryLoads[library.id].isOlderThan(FULL_RELOAD_AFTER)) return

		libraryJob?.cancel()
		libraryJobId = library.id
		libraryJob = viewModelScope.launch {
			loader.loadLibrary(library)
			libraryLoads[library.id] = TimeSource.Monotonic.markNow()
		}
	}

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
