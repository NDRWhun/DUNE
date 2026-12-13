package org.jellyfin.androidtv.ui.home.looks.preview

import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.extensions.ticks
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Where the preview of a video that wasn't started can start, as parts of its runtime.
 */
private const val START_FROM = 0.1
private const val START_UNTIL = 0.5

/**
 * A video left after this part of its runtime was left in the credits, or near them, so its preview doesn't play
 * the part before that point.
 */
private const val RESUME_UNTIL = 0.85

/**
 * The part of a video a preview plays, as positions in the video.
 */
data class LookPreviewClip(
	val start: Duration,
	val end: Duration,
) {
	val length: Duration get() = end - start

	companion object {
		/**
		 * How long a preview plays before it starts over.
		 */
		val LENGTH = 30.seconds

		/**
		 * Videos shorter than this have no preview.
		 */
		val MIN_RUNTIME = 5.minutes

		/**
		 * A video watched at least this far previews the part just before where it was left.
		 */
		val MIN_RESUME = 60.seconds
	}
}

/**
 * Which video a title previews.
 */
enum class LookPreviewPick {
	/**
	 * Movies and episodes preview themselves.
	 */
	ITSELF,

	/**
	 * A series previews the first episode of its first regular season, so not one of the specials.
	 */
	FIRST_REGULAR_EPISODE,

	/**
	 * A season previews its first episode.
	 */
	FIRST_EPISODE,
}

/**
 * Which video the title previews, or null for titles without a preview (everything except movies, series, seasons
 * and episodes, like Live TV, music and photos).
 */
val LookItem.previewPick: LookPreviewPick?
	get() = when (kind) {
		BaseItemKind.MOVIE, BaseItemKind.EPISODE -> LookPreviewPick.ITSELF
		BaseItemKind.SERIES -> LookPreviewPick.FIRST_REGULAR_EPISODE
		BaseItemKind.SEASON -> LookPreviewPick.FIRST_EPISODE
		else -> null
	}

/**
 * The part of [video] a preview plays, or null when it has none (no runtime, or shorter than 5 minutes).
 */
fun lookPreviewClip(video: BaseItemDto, random: Random): LookPreviewClip? = lookPreviewClip(
	runtime = video.runTimeTicks?.takeIf { it > 0 }?.ticks,
	resume = video.userData?.playbackPositionTicks?.takeIf { it > 0 }?.ticks,
	random = random,
)

/**
 * The part of a video a preview plays, or null when it has none: without a [runtime], or shorter than 5 minutes.
 *
 * A video watched for at least a minute and left before 85% of its runtime ([resume] is where it was left) plays
 * the 30 seconds before that point. Others, also those left in the credits, play 30 seconds from a random point
 * between 10% and 50% of the runtime, a new one for every preview.
 */
fun lookPreviewClip(runtime: Duration?, resume: Duration?, random: Random): LookPreviewClip? {
	if (runtime == null || runtime < LookPreviewClip.MIN_RUNTIME) return null

	if (resume != null && resume >= LookPreviewClip.MIN_RESUME && resume < runtime * RESUME_UNTIL) {
		return LookPreviewClip(start = resume - LookPreviewClip.LENGTH, end = resume)
	}

	val start = runtime * (START_FROM + (START_UNTIL - START_FROM) * random.nextDouble())
	return LookPreviewClip(start = start, end = start + LookPreviewClip.LENGTH)
}

/**
 * The first regular season of a series: the lowest season number from 1, so specials (season 0) are skipped.
 * Seasons without a number come after the numbered ones.
 */
fun firstRegularSeason(seasons: List<BaseItemDto>): BaseItemDto? = seasons
	.filter { season -> season.indexNumber != 0 }
	.minByOrNull { season -> season.indexNumber ?: Int.MAX_VALUE }
