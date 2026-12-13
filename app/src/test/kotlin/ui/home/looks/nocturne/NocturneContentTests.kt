package org.jellyfin.androidtv.ui.home.looks.nocturne

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.LookRow
import org.jellyfin.androidtv.ui.home.looks.shared.LookRowKind
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.util.UUID

class NocturneContentTests : FunSpec({
	fun id(name: String): UUID = UUID.nameUUIDFromBytes(name.toByteArray())

	fun item(name: String, kind: BaseItemKind = BaseItemKind.MOVIE) = LookItem(id = id(name), kind = kind, name = name)

	fun library(name: String, collectionType: CollectionType?) = LookLibrary(id(name), name, collectionType)

	test("Recommended titles come first, then the usual rows without empty or repeated ones") {
		val state = HomeLooksState(
			recommended = listOf(item("Suggested"), item("Suggested")),
			continueWatching = listOf(item("Resumed")),
			topMovies = emptyList(),
			genres = listOf(
				LookRow(LookRowKind.GENRE, listOf(item("Funny")), genre = "Comedy"),
				LookRow(LookRowKind.GENRE, listOf(item("Funnier")), genre = "Comedy"),
			),
		)

		val rows = nocturneRows(state)
		rows.map { it.key } shouldBe listOf("RECOMMENDED", "CONTINUE_WATCHING", "genre:Comedy")
		rows.first().items.map { it.name } shouldBe listOf("Suggested")
		rows.last().items.map { it.name } shouldBe listOf("Funny")
	}

	test("Without recommendations the page starts with the usual rows") {
		val state = HomeLooksState(nextUp = listOf(item("Next", BaseItemKind.EPISODE)))

		nocturneRows(state).map { it.kind } shouldBe listOf(LookRowKind.NEXT_UP)
	}

	test("The menu has Series and Movies for the first libraries of their kind and lists the others") {
		val movies = library("Movies", CollectionType.MOVIES)
		val shows = library("Shows", CollectionType.TVSHOWS)
		val kids = library("Kids", CollectionType.MOVIES)
		val music = library("Music", CollectionType.MUSIC)
		val liveTv = library("Live TV", CollectionType.LIVETV)

		nocturneLibraries(listOf(kids, music, shows, liveTv, movies)) shouldBe NocturneLibraries(
			series = shows,
			movies = kids,
			others = listOf(music, movies),
		)
		nocturneLibraries(listOf(music)) shouldBe NocturneLibraries(others = listOf(music))
		nocturneLibraries(emptyList()) shouldBe NocturneLibraries()
	}

	test("Hero items are labeled by their type") {
		item("Running", BaseItemKind.SERIES).copy(isContinuing = true).nocturneHeroLabel shouldBe NocturneHeroLabel.ORIGINAL_SERIES
		item("Ended", BaseItemKind.SERIES).nocturneHeroLabel shouldBe NocturneHeroLabel.SERIES
		item("Episode", BaseItemKind.EPISODE).nocturneHeroLabel shouldBe NocturneHeroLabel.SERIES
		item("Movie").nocturneHeroLabel shouldBe NocturneHeroLabel.MOVIE
		item("Collection", BaseItemKind.BOX_SET).nocturneHeroLabel shouldBe null
	}

	test("The line under a tile names an episode by its own name, and other items by their title") {
		val episode = item("Whiteout", BaseItemKind.EPISODE).copy(seriesName = "Frostline", seasonNumber = 1, episodeNumber = 3)

		// The tile shows the series and the label, or a Thumb picture of the series
		episode.nocturneTileCaption("S1:E3", labelOnTile = true) shouldBe "Whiteout"
		episode.nocturneTileCaption("S1:E3", labelOnTile = false) shouldBe "S1:E3 · Whiteout"
		episode.copy(seasonNumber = null, episodeNumber = null).nocturneTileCaption(null, labelOnTile = false) shouldBe "Whiteout"
		item("Quiet Engines").nocturneTileCaption(null, labelOnTile = false) shouldBe "Quiet Engines"
	}

	test("An episode without a name of its own is named by its series and label under its tile") {
		val episode = item("Frostline", BaseItemKind.EPISODE).copy(seriesName = "Frostline", seasonNumber = 1, episodeNumber = 3)

		episode.nocturneEpisodeName shouldBe null
		episode.nocturneTileCaption("S1:E3", labelOnTile = true) shouldBe "Frostline · S1:E3"
		episode.copy(name = " ").nocturneEpisodeName shouldBe null
		episode.copy(name = "Whiteout").nocturneEpisodeName shouldBe "Whiteout"
		item("Quiet Engines").nocturneEpisodeName shouldBe null
	}

	test("The hero button goes to a series, plays what plays directly and opens the rest") {
		item("Series", BaseItemKind.SERIES).nocturneHeroAction shouldBe NocturneHeroAction.GO_TO_SERIES
		item("Season", BaseItemKind.SEASON).nocturneHeroAction shouldBe NocturneHeroAction.GO_TO_SERIES
		item("Movie").nocturneHeroAction shouldBe NocturneHeroAction.PLAY
		item("Episode", BaseItemKind.EPISODE).nocturneHeroAction shouldBe NocturneHeroAction.PLAY
		item("Collection", BaseItemKind.BOX_SET).nocturneHeroAction shouldBe NocturneHeroAction.OPEN
	}
})
