package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemKind
import java.time.LocalDateTime
import java.util.UUID
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class LookTextTests : FunSpec({
	val now = LocalDateTime.of(2026, 12, 12, 20, 41)

	fun item(name: String, kind: BaseItemKind = BaseItemKind.MOVIE) =
		LookItem(id = UUID.nameUUIDFromBytes(name.toByteArray()), kind = kind, name = name)

	test("Items added in the last 14 days are recently added") {
		item("New").copy(dateCreated = now.minusDays(13)).isRecentlyAdded(now) shouldBe true
		item("Old").copy(dateCreated = now.minusDays(15)).isRecentlyAdded(now) shouldBe false
		item("Unknown").isRecentlyAdded(now) shouldBe false
	}

	test("Series with an episode added in the last 14 days have new episodes") {
		item("Series", BaseItemKind.SERIES).copy(dateLastMediaAdded = now.minusDays(2)).hasNewEpisodes(now) shouldBe true
		item("Series", BaseItemKind.SERIES).copy(dateLastMediaAdded = now.minusDays(20)).hasNewEpisodes(now) shouldBe false
		item("Series", BaseItemKind.SERIES).copy(dateLastMediaAdded = now.minusDays(5)).hasNewEpisodes(now, days = 3) shouldBe false
		item("Movie").copy(dateLastMediaAdded = now.minusDays(2)).hasNewEpisodes(now) shouldBe false
	}

	test("Runtimes are split into hours and minutes") {
		132.minutes.toHoursAndMinutes() shouldBe (2 to 12)
		45.minutes.toHoursAndMinutes() shouldBe (0 to 45)
		(59.minutes + 40.seconds).toHoursAndMinutes() shouldBe (1 to 0)
	}

	test("The standard rows come in the home order and skip empty rows") {
		val state = HomeLooksState(
			continueWatching = listOf(item("Resumed")),
			topMovies = listOf(item("Top movie")),
			latest = listOf(LookRow(LookRowKind.LATEST, listOf(item("New")))),
			topShows = listOf(item("Top show", BaseItemKind.SERIES)),
			genres = listOf(LookRow(LookRowKind.GENRE, listOf(item("Funny")), genre = "Comedy")),
		)

		state.standardRows().map { it.kind } shouldBe listOf(
			LookRowKind.CONTINUE_WATCHING,
			LookRowKind.TOP_MOVIES,
			LookRowKind.LATEST,
			LookRowKind.TOP_SHOWS,
			LookRowKind.GENRE,
		)
		state.topTenIds() shouldBe setOf(item("Top movie").id, item("Top show").id)
	}

	test("Rows keep their key when they reload") {
		val library = LookLibrary(UUID.nameUUIDFromBytes("movies".toByteArray()), "Movies")

		LookRow(LookRowKind.LATEST, emptyList(), library = library).key shouldBe "latest:${library.id}"
		LookRow(LookRowKind.GENRE, listOf(item("Funny")), genre = "Comedy").key shouldBe "genre:Comedy"
		LookRow(LookRowKind.NEXT_UP, emptyList()).key shouldBe "NEXT_UP"
	}

	test("Images are requested at the size they are drawn, in pixels") {
		DpSize(131.dp, 196.dp).toRequestSize(Density(2f)) shouldBe IntSize(262, 392)
		DpSize(100.5.dp, 10.dp).toRequestSize(Density(1.5f)) shouldBe IntSize(151, 15)
		ContentScale.Crop.covers shouldBe true
		ContentScale.Fit.covers shouldBe false
	}
})
