package org.jellyfin.androidtv.ui.home.looks.nocturne

import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.LookRowKind
import org.jellyfin.androidtv.ui.home.looks.shared.playsDirectly
import org.jellyfin.androidtv.ui.home.looks.shared.standardRows
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType

/**
 * The rows of the Nocturne home page: "Recommended for you" first, then the usual home rows. Empty rows are
 * left out, and so are items and rows that show up twice, because the lists need unique keys.
 */
internal fun nocturneRows(state: HomeLooksState): List<LookRow> =
	(listOf(LookRow(LookRowKind.RECOMMENDED, state.recommended)) + state.standardRows())
		.filter { it.items.isNotEmpty() }
		.distinctBy { it.key }
		.map { row -> row.copy(items = row.items.distinctBy { it.id }) }

/**
 * The libraries of the menu: the first series library is "Series", the first movie library "Movies", and the
 * other libraries follow under their own names. Live TV has an item of its own.
 */
internal data class NocturneLibraries(
	val series: LookLibrary? = null,
	val movies: LookLibrary? = null,
	val others: List<LookLibrary> = emptyList(),
)

internal fun nocturneLibraries(libraries: List<LookLibrary>): NocturneLibraries {
	val series = libraries.firstOrNull { it.collectionType == CollectionType.TVSHOWS }
	val movies = libraries.firstOrNull { it.collectionType == CollectionType.MOVIES }
	val others = libraries.filter { it != series && it != movies && it.collectionType != CollectionType.LIVETV }
	return NocturneLibraries(series, movies, others)
}

/**
 * The small label above the title of a hero item.
 */
internal enum class NocturneHeroLabel {
	/**
	 * A series that is still running. Jellyfin can't tell which series are originals of a service, so the
	 * running ones get this label.
	 */
	ORIGINAL_SERIES,
	SERIES,
	MOVIE,
}

internal val LookItem.nocturneHeroLabel: NocturneHeroLabel?
	get() = when (kind) {
		BaseItemKind.SERIES -> if (isContinuing) NocturneHeroLabel.ORIGINAL_SERIES else NocturneHeroLabel.SERIES
		BaseItemKind.SEASON, BaseItemKind.EPISODE -> NocturneHeroLabel.SERIES
		BaseItemKind.MOVIE -> NocturneHeroLabel.MOVIE
		else -> null
	}

/**
 * What the button of a hero item does.
 */
internal enum class NocturneHeroAction {
	/**
	 * "Go to series": opens the series.
	 */
	GO_TO_SERIES,

	/**
	 * "Play": plays the item from where it was left.
	 */
	PLAY,

	/**
	 * "Open": opens items that don't play directly, like collections.
	 */
	OPEN,
}

internal val LookItem.nocturneHeroAction: NocturneHeroAction
	get() = when {
		kind == BaseItemKind.SERIES || kind == BaseItemKind.SEASON -> NocturneHeroAction.GO_TO_SERIES
		playsDirectly -> NocturneHeroAction.PLAY
		else -> NocturneHeroAction.OPEN
	}
