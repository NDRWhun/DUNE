package org.jellyfin.androidtv.ui.home.looks.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.time.DayOfWeek
import java.util.UUID
import kotlin.time.Duration.Companion.minutes
import org.jellyfin.sdk.model.api.DayOfWeek as ApiDayOfWeek

class LookMappingTests : FunSpec({
	fun userData(itemId: UUID, played: Boolean = false, percentage: Double? = null, favorite: Boolean = false) =
		UserItemDataDto(
			playedPercentage = percentage,
			playbackPositionTicks = 0,
			playCount = 0,
			isFavorite = favorite,
			played = played,
			key = "key",
			itemId = itemId,
		)

	test("A movie keeps its details, progress and images") {
		val id = UUID.randomUUID()
		val item = BaseItemDto(
			id = id,
			type = BaseItemKind.MOVIE,
			name = "Quiet Engines",
			productionYear = 2026,
			runTimeTicks = 84_000_000_000L,
			genres = listOf("Science Fiction"),
			officialRating = "PG-13",
			communityRating = 8.4f,
			imageTags = mapOf(ImageType.PRIMARY to "poster", ImageType.THUMB to "thumb", ImageType.LOGO to "logo"),
			backdropImageTags = listOf("backdrop"),
			userData = userData(id, percentage = 25.0, favorite = true),
		).toLookItem()

		item.title shouldBe "Quiet Engines"
		item.year shouldBe 2026
		item.runtime shouldBe 140.minutes
		item.genres shouldBe listOf("Science Fiction")
		item.progress shouldBe 0.25f
		item.played shouldBe false
		item.favorite shouldBe true
		item.images.poster?.tag shouldBe "poster"
		item.images.landscape?.tag shouldBe "thumb"
		item.images.backdrop?.tag shouldBe "backdrop"
		item.images.logo?.tag shouldBe "logo"
	}

	test("An episode uses the poster, backdrop and logo of its series, and the series name as title") {
		val seriesId = UUID.randomUUID()
		val item = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.EPISODE,
			name = "Whiteout",
			seriesId = seriesId,
			seriesName = "Frostline",
			parentIndexNumber = 1,
			indexNumber = 3,
			imageTags = mapOf(ImageType.PRIMARY to "still"),
			seriesPrimaryImageTag = "series poster",
			parentLogoItemId = seriesId,
			parentLogoImageTag = "series logo",
			parentBackdropItemId = seriesId,
			parentBackdropImageTags = listOf("series backdrop"),
		).toLookItem()

		item.title shouldBe "Frostline"
		item.name shouldBe "Whiteout"
		item.seasonNumber shouldBe 1
		item.episodeNumber shouldBe 3
		item.images.poster?.tag shouldBe "series poster"
		item.images.poster?.item shouldBe seriesId
		item.images.landscape?.tag shouldBe "still"
		item.images.backdrop?.tag shouldBe "series backdrop"
		item.images.logo?.tag shouldBe "series logo"
	}

	test("Watched and unstarted items have no progress") {
		val id = UUID.randomUUID()
		val watched = BaseItemDto(id = id, type = BaseItemKind.MOVIE, userData = userData(id, played = true, percentage = 100.0))
		val unstarted = BaseItemDto(id = id, type = BaseItemKind.MOVIE, userData = userData(id, percentage = 0.0))

		watched.toLookItem().progress.shouldBeNull()
		watched.toLookItem().played shouldBe true
		unstarted.toLookItem().progress.shouldBeNull()
	}

	test("A continuing series keeps its seasons and air days") {
		val item = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.SERIES,
			status = "Continuing",
			airDays = listOf(ApiDayOfWeek.FRIDAY),
			childCount = 3,
		).toLookItem()

		item.isContinuing shouldBe true
		item.airDays shouldBe listOf(DayOfWeek.FRIDAY)
		item.childCount shouldBe 3
		BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.SERIES, status = "Ended").toLookItem().isContinuing shouldBe false
	}

	test("Without a thumb or backdrop only a wide primary image is used for landscape tiles") {
		fun landscapeTag(aspectRatio: Double) = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.MOVIE,
			imageTags = mapOf(ImageType.PRIMARY to "primary"),
			primaryImageAspectRatio = aspectRatio,
		).toLookItem().images.landscape?.tag

		landscapeTag(1.78) shouldBe "primary"
		landscapeTag(0.67).shouldBeNull()
	}
})
