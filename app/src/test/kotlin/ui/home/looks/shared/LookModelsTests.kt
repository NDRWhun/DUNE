package org.jellyfin.androidtv.ui.home.looks.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.JellyfinImageSource
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import java.util.UUID

class LookModelsTests : FunSpec({
	fun image(type: ImageType, source: JellyfinImageSource = JellyfinImageSource.ITEM) = JellyfinImage(
		item = UUID.randomUUID(),
		source = source,
		type = type,
		tag = type.name,
		blurHash = null,
		aspectRatio = null,
		index = null,
	)

	fun item(name: String, kind: BaseItemKind = BaseItemKind.MOVIE) =
		LookItem(id = UUID.nameUUIDFromBytes(name.toByteArray()), kind = kind, name = name)

	fun episode(seriesName: String? = "Frostline", season: Int? = 2, episode: Int? = 5) =
		item("Whiteout", BaseItemKind.EPISODE).copy(seriesName = seriesName, seasonNumber = season, episodeNumber = episode)

	fun LookItem.shortLabel() = episodeLabel(season = { "S$it" }, episode = { "E$it" })

	test("Only a Thumb image of the item, its parent or its series shows the title on a wide tile") {
		LookImages(landscape = image(ImageType.THUMB)).landscapeShowsTitle shouldBe true
		LookImages(landscape = image(ImageType.THUMB, JellyfinImageSource.PARENT)).landscapeShowsTitle shouldBe true
		LookImages(landscape = image(ImageType.THUMB, JellyfinImageSource.SERIES)).landscapeShowsTitle shouldBe true

		LookImages(landscape = image(ImageType.BACKDROP)).landscapeShowsTitle shouldBe false
		LookImages(landscape = image(ImageType.BACKDROP, JellyfinImageSource.PARENT)).landscapeShowsTitle shouldBe false
		LookImages(landscape = image(ImageType.PRIMARY)).landscapeShowsTitle shouldBe false
		LookImages(landscape = image(ImageType.PRIMARY, JellyfinImageSource.SERIES)).landscapeShowsTitle shouldBe false
		LookImages().landscapeShowsTitle shouldBe false
	}

	test("A wide tile shows the title only when the server has a Thumb image for it") {
		val seriesId = UUID.randomUUID()
		fun movieDto(vararg imageTypes: ImageType) = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.MOVIE,
			imageTags = imageTypes.associateWith { it.name },
			backdropImageTags = listOf("backdrop"),
		)
		fun episodeDto(still: Boolean, seriesThumb: Boolean, parentThumb: Boolean = false) = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.EPISODE,
			seriesId = seriesId,
			imageTags = if (still) mapOf(ImageType.PRIMARY to "still") else emptyMap(),
			primaryImageAspectRatio = if (still) 16.0 / 9 else null,
			seriesThumbImageTag = if (seriesThumb) "series thumb" else null,
			parentThumbItemId = if (parentThumb) seriesId else null,
			parentThumbImageTag = if (parentThumb) "parent thumb" else null,
			parentBackdropItemId = seriesId,
			parentBackdropImageTags = listOf("series backdrop"),
		)

		movieDto(ImageType.PRIMARY, ImageType.THUMB).toLookImages().landscapeShowsTitle shouldBe true
		// Without a Thumb image a wide tile shows the backdrop
		movieDto(ImageType.PRIMARY, ImageType.LOGO).toLookImages().landscapeShowsTitle shouldBe false

		// An episode shows its still, even when its series has a Thumb image
		episodeDto(still = true, seriesThumb = true).toLookImages().landscapeShowsTitle shouldBe false
		// Without a still it falls back to a Thumb image of its series, or else to the series backdrop
		episodeDto(still = false, seriesThumb = true).toLookImages().landscapeShowsTitle shouldBe true
		episodeDto(still = false, seriesThumb = false, parentThumb = true).toLookImages().landscapeShowsTitle shouldBe true
		episodeDto(still = false, seriesThumb = false).toLookImages().landscapeShowsTitle shouldBe false
	}

	test("Only a picture wider than tall is wide, and the rows ask the server for that") {
		fun primary(aspectRatio: Float?) = image(ImageType.PRIMARY).copy(aspectRatio = aspectRatio)

		primary(16f / 9).isWide shouldBe true
		primary(2f / 3).isWide shouldBe false
		primary(1f).isWide shouldBe false
		// Without the aspect ratio an image doesn't count as wide
		primary(null).isWide shouldBe false

		// The server only sends the aspect ratio of primary images when the request asks for it
		(ItemFields.PRIMARY_IMAGE_ASPECT_RATIO in LookQueries.fields) shouldBe true
	}

	test("A video without a poster shows a frame of it on wide tiles, which doesn't show the title") {
		val video = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.VIDEO,
			imageTags = mapOf(ImageType.PRIMARY to "frame"),
			primaryImageAspectRatio = 16.0 / 9,
		).toLookImages()

		video.landscape?.tag shouldBe "frame"
		video.landscapeShowsTitle shouldBe false
		video.poster?.isWide shouldBe true

		// An episode's own picture is a still
		BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.EPISODE,
			imageTags = mapOf(ImageType.PRIMARY to "still"),
			primaryImageAspectRatio = 16.0 / 9,
		).toLookImages().primary?.isWide shouldBe true
	}

	test("A tile is named after the series of its episode") {
		episode().title shouldBe "Frostline"
		episode().name shouldBe "Whiteout"
		episode(seriesName = null).title shouldBe "Whiteout"
		episode(seriesName = " ").title shouldBe "Whiteout"
		item("Quiet Engines").copy(seriesName = "Frostline").title shouldBe "Quiet Engines"
		item("Frostline", BaseItemKind.SERIES).title shouldBe "Frostline"
	}

	test("An episode has a short season and episode label") {
		episode().shortLabel() shouldBe "S2:E5"
		episode(season = null).shortLabel() shouldBe "E5"
		episode(episode = null).shortLabel() shouldBe "S2"
		episode(season = null, episode = null).shortLabel().shouldBeNull()
		item("Frostline", BaseItemKind.SERIES).copy(seasonNumber = 1, episodeNumber = 2).shortLabel().shouldBeNull()
	}
})
