package org.jellyfin.androidtv.ui.playback.overlay.look

import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.Locale

/**
 * The look of the video player controls: the home look, or null for the original controls. The Classic look keeps
 * them, and so does Live TV in every look, for its guide, channel bar and recording buttons.
 *
 * @param startItemKind the kind of the item playback starts with: a channel is Live TV
 */
fun playerLook(homeStyle: HomeStyle, startItemKind: BaseItemKind?): HomeStyle? = when {
	homeStyle == HomeStyle.CLASSIC -> null
	startItemKind == BaseItemKind.TV_CHANNEL -> null
	else -> homeStyle
}

private const val MILLIS_PER_SECOND = 1000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3600L

/**
 * A time of a video like "42:13", or "1:02:03" from an hour on. With [withHours] the hours always show, like
 * "0:42:13".
 */
fun formatPlayerTime(millis: Long, withHours: Boolean = false): String {
	val seconds = millis.coerceAtLeast(0) / MILLIS_PER_SECOND
	val hours = seconds / SECONDS_PER_HOUR
	val minutes = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
	val rest = seconds % SECONDS_PER_MINUTE

	// Only digits and colons, the same in every language
	return if (hours > 0 || withHours) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, rest)
	else String.format(Locale.US, "%d:%02d", minutes, rest)
}

/**
 * The time left of a video: what is left of [durationMillis] after [positionMillis], never less than zero.
 */
fun remainingMillis(positionMillis: Long, durationMillis: Long): Long =
	(durationMillis - positionMillis).coerceAtLeast(0)

/**
 * The season and episode of an episode, like "S1:E3" with [separator] ":" or "S1 E3" with " ": [season] and
 * [episode] write the two numbers, like "S1" and "E3". A missing number is left out, and without both it is null.
 */
inline fun playerEpisodeLabel(
	seasonNumber: Int?,
	episodeNumber: Int?,
	separator: String,
	season: (Int) -> String,
	episode: (Int) -> String,
): String? = listOfNotNull(seasonNumber?.let { season(it) }, episodeNumber?.let { episode(it) })
	.joinToString(separator)
	.ifEmpty { null }

/**
 * The line of an episode under or over its series name: [format] puts the [label] (like "S1:E3") and the episode
 * [name] together. Without one of them it is the other one alone, and without both it is null.
 */
inline fun playerEpisodeLine(
	label: String?,
	name: String?,
	format: (label: String, name: String) -> String,
): String? {
	val episodeName = name?.takeIf { it.isNotBlank() }
	return when {
		label != null && episodeName != null -> format(label, episodeName)
		label != null -> label
		else -> episodeName
	}
}

/**
 * A playback speed like "1.25×", "0.5×" or "2×".
 */
fun formatPlayerSpeed(speed: Float): String =
	String.format(Locale.US, "%.2f", speed).removeSuffix("0").removeSuffix("0").removeSuffix(".") + "×"
