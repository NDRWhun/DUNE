package org.jellyfin.androidtv.ui.playback.overlay.look

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import org.jellyfin.androidtv.preference.constant.ZoomMode
import org.jellyfin.androidtv.ui.playback.VideoSpeedController
import java.util.UUID

/**
 * What the player plays, for the controls of a look.
 */
@Immutable
data class PlayerMedia(
	val itemId: UUID? = null,
	/**
	 * The series name of an episode, the name of anything else.
	 */
	val title: String = "",
	val seriesName: String? = null,
	/**
	 * The episode's own name, null for anything else.
	 */
	val episodeName: String? = null,
	val seasonNumber: Int? = null,
	val episodeNumber: Int? = null,
	val overview: String? = null,
	val isEpisode: Boolean = false,
	val seriesId: UUID? = null,
	val seasonId: UUID? = null,
	val positionMs: Long = 0,
	val durationMs: Long = 0,
	val bufferedMs: Long = 0,
	val playing: Boolean = false,
	val paused: Boolean = false,
	val canSeek: Boolean = false,
	val hasNext: Boolean = false,
	val hasPrevious: Boolean = false,
)

/**
 * The panels the controls open over the video.
 */
enum class PlayerPanel {
	AUDIO_SUBTITLES,

	/**
	 * Speed, quality and zoom.
	 */
	SETTINGS,

	/**
	 * Only the speed, for the Speed button of the Ember look.
	 */
	SPEED,
	EPISODES,
}

/**
 * The state of the controls themselves.
 */
@Immutable
data class PlayerControlsState(
	val visible: Boolean = false,
	val panel: PlayerPanel? = null,
	/**
	 * The information over the paused video of the Ember look.
	 */
	val pausedInfo: Boolean = false,
	/**
	 * Goes up with every key press while the controls show, and restarts the time they hide after.
	 */
	val interaction: Int = 0,
	/**
	 * Goes up every time the controls open, for the look to focus its first button.
	 */
	val opened: Int = 0,
	/**
	 * Where the seek bar is moved to while Left and Right are pressed on it, before the player seeks there.
	 */
	val scrubMs: Long? = null,
)

@Immutable
data class PlayerTrack(
	val index: Int,
	val title: String,
)

/**
 * The audio and subtitle tracks, read when the panel opens.
 */
@Immutable
data class PlayerTracks(
	val audio: List<PlayerTrack> = emptyList(),
	val subtitles: List<PlayerTrack> = emptyList(),
	val audioIndex: Int = -1,
	/**
	 * -1 when the subtitles are off.
	 */
	val subtitleIndex: Int = -1,
)

/**
 * Speed, quality and zoom, read when a settings panel opens.
 */
@Immutable
data class PlayerSettings(
	val speed: VideoSpeedController.SpeedSteps = VideoSpeedController.SpeedSteps.SPEED_1_00,
	/**
	 * The key of the maximum bitrate in the quality profiles.
	 */
	val quality: String = "",
	val zoom: ZoomMode = ZoomMode.FIT,
)

/**
 * The trickplay picture of the moment the seek bar is moved to.
 */
@Immutable
data class PlayerThumbnail(
	val positionMs: Long,
	val image: ImageBitmap,
)
