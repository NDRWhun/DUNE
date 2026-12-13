package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.setValue

/**
 * Where focus is on the Nocturne page, or was last: the section (the hero or a row) and the tile of every row.
 * Focus that comes back to the page or to a row goes there again.
 *
 * It is kept in the saved state, so focus also comes back to the same tile when the home screen returns from
 * another screen, like the details of that tile. Sections and tiles are kept by key, and by position for when a
 * reload takes them away: the one in their place gets focus then.
 */
@Stable
internal class NocturneFocus(
	section: String? = null,
	private var lastSectionIndex: Int = 0,
	private val tiles: MutableMap<String, String> = mutableMapOf(),
	private val tileIndexes: MutableMap<String, Int> = mutableMapOf(),
) {
	/**
	 * The key of the section with focus, or that had it last. Null until something on the page had focus.
	 */
	var section by mutableStateOf(section)
		private set

	/**
	 * Whether the page has focus right now. It isn't state: it is read while the page changes, to know whether
	 * the page had focus before that change.
	 */
	var pageFocused = false

	/**
	 * How many changes of the page are being checked for lost focus. A change that comes while one is checked is
	 * checked as well.
	 */
	var pageChecks = 0

	fun onSectionFocused(key: String, index: Int) {
		section = key
		lastSectionIndex = index
	}

	fun onTileFocused(row: String, item: String, index: Int) {
		tiles[row] = item
		tileIndexes[row] = index
	}

	/**
	 * The position of the section to focus, among the sections with these [keys].
	 */
	fun sectionIndex(keys: List<String>): Int? = nocturneFocusIndex(keys, section, lastSectionIndex)

	/**
	 * The position of the tile to focus in [row], whose tiles have these [keys].
	 */
	fun tileIndex(row: String, keys: List<String>): Int? = nocturneFocusIndex(keys, tiles[row], tileIndexes[row] ?: 0)

	companion object {
		private const val SECTION = "section"
		private const val SECTION_INDEX = "sectionIndex"
		private const val TILE = "tile:"
		private const val INDEX = "index:"

		val Saver: Saver<NocturneFocus, Any> = mapSaver(
			save = { focus ->
				buildMap<String, Any?> {
					focus.section?.let { put(SECTION, it) }
					put(SECTION_INDEX, focus.lastSectionIndex)
					focus.tiles.forEach { (row, item) -> put(TILE + row, item) }
					focus.tileIndexes.forEach { (row, index) -> put(INDEX + row, index) }
				}
			},
			restore = { saved ->
				val tiles = mutableMapOf<String, String>()
				val tileIndexes = mutableMapOf<String, Int>()
				saved.forEach { (name, value) ->
					when {
						name.startsWith(TILE) && value is String -> tiles[name.removePrefix(TILE)] = value
						name.startsWith(INDEX) && value is Int -> tileIndexes[name.removePrefix(INDEX)] = value
					}
				}
				NocturneFocus(
					section = saved[SECTION] as? String,
					lastSectionIndex = saved[SECTION_INDEX] as? Int ?: 0,
					tiles = tiles,
					tileIndexes = tileIndexes,
				)
			},
		)
	}
}

/**
 * The position to focus in a list with these [keys]: where [key] is, or [index] when that key isn't in the list
 * (any more), so the one in its place gets focus. Null when the list is empty.
 */
internal fun nocturneFocusIndex(keys: List<String>, key: String?, index: Int): Int? {
	if (keys.isEmpty()) return null
	val found = if (key == null) -1 else keys.indexOf(key)
	return if (found >= 0) found else index.coerceIn(0, keys.lastIndex)
}
