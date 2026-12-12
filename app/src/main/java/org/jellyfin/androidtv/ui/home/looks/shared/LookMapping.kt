package org.jellyfin.androidtv.ui.home.looks.shared

import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.parentBackdropImages
import org.jellyfin.androidtv.util.apiclient.parentImages
import org.jellyfin.androidtv.util.apiclient.primaryImage
import org.jellyfin.androidtv.util.apiclient.seriesPrimaryImage
import org.jellyfin.androidtv.util.apiclient.seriesThumbImage
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.UserDto
import org.jellyfin.sdk.model.extensions.ticks
import java.time.DayOfWeek

private const val SERIES_STATUS_CONTINUING = "Continuing"
private const val PERCENT = 100f

fun BaseItemDto.toLookItem() = LookItem(
	id = id,
	kind = type,
	name = name.orEmpty(),
	seriesId = seriesId,
	seriesName = seriesName,
	seasonNumber = parentIndexNumber,
	episodeNumber = indexNumber,
	overview = overview?.takeIf { it.isNotBlank() },
	genres = genres.orEmpty(),
	year = productionYear,
	runtime = runTimeTicks?.takeIf { it > 0 }?.ticks,
	officialRating = officialRating?.takeIf { it.isNotBlank() },
	communityRating = communityRating,
	childCount = childCount,
	dateCreated = dateCreated,
	dateLastMediaAdded = dateLastMediaAdded,
	isContinuing = status.equals(SERIES_STATUS_CONTINUING, ignoreCase = true),
	airDays = airDays.orEmpty().map { DayOfWeek.valueOf(it.name) },
	progress = userData?.playedPercentage
		?.takeIf { it > 0 && userData?.played != true }
		?.let { (it.toFloat() / PERCENT).coerceIn(0f, 1f) },
	played = userData?.played == true,
	favorite = userData?.isFavorite == true,
	images = toLookImages(),
)

fun BaseItemDto.toLookImages(): LookImages {
	val own = itemImages
	val parent = parentImages
	val primary = own[ImageType.PRIMARY]
	val thumb = own[ImageType.THUMB] ?: parent[ImageType.THUMB] ?: seriesThumbImage
	val backdrop = itemBackdropImages.firstOrNull() ?: parentBackdropImages.firstOrNull()

	return when (type) {
		BaseItemKind.EPISODE -> LookImages(
			primary = primary,
			poster = seriesPrimaryImage ?: parent[ImageType.PRIMARY] ?: primary,
			landscape = primary ?: thumb ?: backdrop,
			backdrop = backdrop,
			logo = own[ImageType.LOGO] ?: parent[ImageType.LOGO],
		)

		BaseItemKind.SEASON -> LookImages(
			primary = primary,
			poster = primary ?: seriesPrimaryImage,
			landscape = thumb ?: backdrop,
			backdrop = backdrop,
			logo = own[ImageType.LOGO] ?: parent[ImageType.LOGO],
		)

		else -> LookImages(
			primary = primary,
			poster = primary,
			landscape = thumb ?: backdrop ?: primary?.takeIf { (it.aspectRatio ?: 0f) > 1f },
			backdrop = backdrop,
			logo = own[ImageType.LOGO] ?: parent[ImageType.LOGO],
		)
	}
}

fun BaseItemDto.toLookLibrary() = LookLibrary(
	id = id,
	name = name.orEmpty(),
	collectionType = collectionType,
	image = itemImages[ImageType.PRIMARY],
)

fun UserDto.toLookUser() = LookUser(
	id = id,
	name = name.orEmpty(),
	avatar = primaryImage,
)
