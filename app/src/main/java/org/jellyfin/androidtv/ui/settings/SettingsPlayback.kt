package org.jellyfin.androidtv.ui.settings

import android.os.Build
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.AudioBehavior
import org.jellyfin.androidtv.preference.constant.AudioLanguage
import org.jellyfin.androidtv.preference.constant.NextUpBehavior
import org.jellyfin.androidtv.preference.constant.RefreshRateSwitchingBehavior
import org.jellyfin.androidtv.preference.constant.SkipDuration
import org.jellyfin.androidtv.preference.constant.StillWatchingBehavior
import org.jellyfin.androidtv.preference.constant.SubtitleLanguage
import org.jellyfin.androidtv.preference.constant.ZoomMode
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentAction
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentRepository
import org.jellyfin.sdk.model.api.MediaSegmentType
import java.text.NumberFormat
import kotlin.math.roundToInt

/**
 * Playing videos: what comes next, skipping, starting, the video and the player's buttons.
 */
@Suppress("LongMethod", "MagicNumber")
internal fun SettingsStores.playbackPage(data: SettingsData) = categoryPage(SettingsCategory.PLAYBACK) {
	val queuing = user[UserPreferences.mediaQueuingEnabled]
	val nextUp = user[UserPreferences.nextUpBehavior]

	section(title = res(R.string.look_settings_up_next)) {
		toggle(user.bindValue(UserPreferences.mediaQueuingEnabled), res(R.string.lbl_tv_queuing))
		choice(
			binding = user.bindEnum(UserPreferences.nextUpBehavior),
			title = res(R.string.pref_next_up_behavior_title),
			options = enumOptions(NextUpBehavior.entries),
			enabled = queuing,
		)
		slider(
			binding = user.bindValue(UserPreferences.nextUpTimeout),
			title = res(R.string.pref_next_up_timeout_title),
			summary = res(R.string.pref_next_up_timeout_summary),
			range = 0..30_000 step 1_000,
			format = { if (it == 0) res(R.string.pref_next_up_timeout_disabled) else seconds(it) },
			enabled = queuing && nextUp != NextUpBehavior.DISABLED,
		)
		choice(
			binding = user.bindEnum(UserPreferences.stillWatchingBehavior),
			title = res(R.string.pref_still_watching_behavior_title),
			options = enumOptions(StillWatchingBehavior.entries),
			enabled = queuing,
		)
	}

	section(title = res(R.string.look_settings_skipping)) {
		for (type in MediaSegmentRepository.SupportedTypes) {
			choice(
				binding = segments.bindAction(type),
				title = res(segmentTitle(type)),
				options = enumOptions(MediaSegmentAction.entries),
			)
		}
		choice(
			binding = user.bindEnum(UserPreferences.skipDuration),
			title = res(R.string.look_settings_skip_button),
			// The old labels call 8 seconds "Default"
			options = SkipDuration.entries.map { ChoiceOption(it, duration(it.duration.inWholeSeconds.toInt())) },
		)
		slider(
			binding = userSettings.bindValue(userSettings.skipForwardLength),
			title = res(R.string.skip_forward_length),
			range = 5_000..30_000 step 5_000,
			format = ::seconds,
		)
		slider(
			binding = userSettings.bindValue(userSettings.skipBackLength),
			title = res(R.string.look_settings_skip_back),
			range = 5_000..30_000 step 5_000,
			format = ::seconds,
		)
		toggle(
			binding = user.bindValue(UserPreferences.dpadSkipWhenHidden),
			title = res(R.string.pref_dpad_skip_when_hidden),
			summary = res(R.string.pref_dpad_skip_when_hidden_summary),
		)
	}

	section(title = res(R.string.look_settings_starting)) {
		choice(
			binding = user.bindValue(UserPreferences.resumeSubtractDuration).map(
				read = { value: String -> value.toIntOrNull() ?: 0 },
				write = { seconds: Int -> seconds.toString() },
			),
			title = res(R.string.lbl_resume_preroll),
			options = RESUME_PREROLL_SECONDS.map { ChoiceOption(it, if (it == 0) res(R.string.lbl_none) else duration(it)) },
		)
		toggle(
			binding = user.bindValue(UserPreferences.cinemaModeEnabled),
			title = res(R.string.lbl_enable_cinema_mode),
			summary = res(R.string.sum_enable_cinema_mode),
		)
		toggle(
			binding = user.bindValue(UserPreferences.playIntro),
			title = res(R.string.pref_play_intro),
			summary = res(R.string.pref_play_intro_description),
		)
		toggle(
			binding = user.bindValue(UserPreferences.playIntroOnStart),
			title = res(R.string.pref_play_intro_on_start),
			summary = res(R.string.pref_play_intro_on_start_description),
		)
	}

	section(title = res(R.string.pref_video)) {
		choice(
			binding = user.bindValue(UserPreferences.maxBitrate),
			title = res(R.string.pref_max_bitrate_title),
			options = data.bitrates.map { ChoiceOption(it, bitrate(it)) },
		)
		choice(
			binding = user.bindEnum(UserPreferences.refreshRateSwitchingBehavior),
			title = res(R.string.lbl_refresh_switching),
			options = enumOptions(RefreshRateSwitchingBehavior.entries),
		)
		choice(
			binding = user.bindEnum(UserPreferences.playerZoomMode),
			title = res(R.string.default_video_zoom),
			options = enumOptions(ZoomMode.entries),
		)
		toggle(user.bindValue(UserPreferences.useExternalPlayer), res(R.string.pref_external_player))
	}

	section(title = res(R.string.look_settings_player)) {
		slider(
			binding = user.bindValue(UserPreferences.playerControlsHideDuration),
			title = res(R.string.look_settings_controls_hide),
			range = 1_000..30_000 step 1_000,
			format = ::seconds,
		)
		key(
			binding = user.bindValue(UserPreferences.shortcutAudioTrack),
			title = res(R.string.pref_audio_track_button),
			defaultKeyCode = UserPreferences.shortcutAudioTrack.defaultValue,
		)
		key(
			binding = user.bindValue(UserPreferences.shortcutSubtitleTrack),
			title = res(R.string.pref_subtitle_track_button),
			defaultKeyCode = UserPreferences.shortcutSubtitleTrack.defaultValue,
		)
	}
}

/**
 * Subtitles: a preview, the language, and how they look.
 */
@Suppress("MagicNumber")
internal fun SettingsStores.subtitlesPage() = categoryPage(SettingsCategory.SUBTITLES) {
	val background = argb(user[UserPreferences.subtitlesBackgroundColor])

	section {
		add(SettingItem.SubtitlePreview("subtitle_preview", res(R.string.look_settings_subtitle_sample), subtitleStyle()))
		choice(
			binding = user.bindEnum(UserPreferences.defaultSubtitleLanguage),
			title = res(R.string.pref_subtitle_default_language),
			options = SubtitleLanguage.entries.map {
				val label = when (it) {
					SubtitleLanguage.DEFAULT -> res(R.string.look_settings_default)
					SubtitleLanguage.NONE -> res(R.string.lbl_none)
					else -> raw(it.displayName)
				}
				ChoiceOption(it, label)
			},
		)
		slider(
			binding = user.bindValue(UserPreferences.subtitlesTextSize).map(
				read = { size: Float -> (size * PERCENT).roundToInt() },
				write = { percent: Int -> percent / PERCENT },
			),
			title = res(R.string.pref_subtitles_size),
			range = 25..250 step 25,
			format = ::percent,
		)
		choice(
			binding = user.bindValue(UserPreferences.subtitlesTextColor).map(read = ::argb, write = ::storedColor),
			title = res(R.string.lbl_subtitle_text_color),
			options = colorOptions(withNone = false),
		)
		choice(
			binding = user.bindValue(UserPreferences.subtitleTextStrokeColor).map(read = ::argb, write = ::storedColor),
			title = res(R.string.lbl_subtitle_text_stroke_color),
			options = colorOptions(withNone = true),
		)
		choice(
			binding = subtitleBackgroundBinding(),
			title = res(R.string.lbl_subtitle_background_color),
			options = colorOptions(withNone = true),
		)
		slider(
			binding = subtitleOpacityBinding(),
			title = res(R.string.pref_subtitles_background_opacity),
			range = 20..100 step 10,
			format = ::percent,
			enabled = alpha(background) > 0,
		)
		toggle(
			binding = user.bindValue(UserPreferences.subtitlesTextWeightValue).map(
				id = UserPreferences.subtitlesTextWeightValue.key,
				read = { weight: Int -> weight == BOLD_WEIGHT },
				write = { bold: Boolean -> if (bold) BOLD_WEIGHT else NORMAL_WEIGHT },
			),
			title = res(R.string.pref_subtitles_bold),
		)
	}
}

/**
 * Audio: the language, the tracks to skip, and how sound leaves the device.
 */
internal fun SettingsStores.audioPage(data: SettingsData) = categoryPage(SettingsCategory.AUDIO) {
	section {
		choice(
			binding = user.bindEnum(UserPreferences.defaultAudioLanguage),
			title = res(R.string.pref_audio_default_language),
			options = AudioLanguage.entries.map {
				ChoiceOption(it, if (it == AudioLanguage.NONE) res(R.string.look_settings_default) else raw(it.displayName))
			},
		)
		toggle(user.bindValue(UserPreferences.skipCommentaryTracks), res(R.string.pref_skip_commentary_tracks))
		choice(
			binding = user.bindEnum(UserPreferences.audioBehaviour),
			title = res(R.string.lbl_audio_output),
			options = enumOptions(AudioBehavior.entries),
		)
		toggle(
			binding = user.bindValue(UserPreferences.ac3Enabled),
			title = res(R.string.lbl_bitstream_ac3),
			summary = res(R.string.desc_bitstream_ac3),
		)
		toggle(
			binding = user.bindValue(UserPreferences.audioNightMode),
			title = res(R.string.pref_audio_night_mode),
			summary = res(R.string.desc_audio_night_mode),
			enabled = data.device.sdk >= Build.VERSION_CODES.P,
		)
	}
}

/**
 * The current subtitle settings, as the player uses them.
 */
internal fun SettingsStores.subtitleStyle() = SubtitleStyle(
	textColor = argb(user[UserPreferences.subtitlesTextColor]),
	backgroundColor = argb(user[UserPreferences.subtitlesBackgroundColor]),
	strokeColor = argb(user[UserPreferences.subtitleTextStrokeColor]),
	size = user[UserPreferences.subtitlesTextSize],
	bold = user[UserPreferences.subtitlesTextWeightValue] == BOLD_WEIGHT,
)

/**
 * The colour of the subtitle background without its opacity, which has a setting of its own. Picking a colour keeps
 * the opacity; picking none hides the background.
 */
private fun SettingsStores.subtitleBackgroundBinding() = SettingBinding(
	keys = setOf(UserPreferences.subtitlesBackgroundColor.key),
	get = {
		val color = argb(user[UserPreferences.subtitlesBackgroundColor])
		if (alpha(color) == 0) NO_COLOR else color or OPAQUE
	},
	set = { color: Long ->
		val current = alpha(argb(user[UserPreferences.subtitlesBackgroundColor]))
		val newAlpha = if (alpha(color) == 0) 0 else current.takeIf { it != 0 } ?: FULL_ALPHA
		user[UserPreferences.subtitlesBackgroundColor] = storedColor(withAlpha(color, newAlpha))
	},
)

/**
 * The opacity of the subtitle background, in percent.
 */
private fun SettingsStores.subtitleOpacityBinding() = SettingBinding(
	keys = setOf(UserPreferences.subtitlesBackgroundColor.key),
	id = "subtitles_background_opacity",
	get = { (alpha(argb(user[UserPreferences.subtitlesBackgroundColor])) * PERCENT / FULL_ALPHA).roundToInt() },
	set = { percent: Int ->
		val color = argb(user[UserPreferences.subtitlesBackgroundColor])
		user[UserPreferences.subtitlesBackgroundColor] = storedColor(withAlpha(color, (percent / PERCENT * FULL_ALPHA + 0.5f).toInt()))
	},
)

/**
 * The action for a kind of media segment, like intros.
 */
private fun MediaSegmentRepository.bindAction(type: MediaSegmentType) = SettingBinding(
	keys = setOf(UserPreferences.mediaSegmentActions.key),
	id = "segment_${type.serialName}",
	get = { getDefaultSegmentTypeAction(type) },
	set = { action: MediaSegmentAction -> setDefaultSegmentTypeAction(type, action) },
)

private fun segmentTitle(type: MediaSegmentType) = when (type) {
	MediaSegmentType.COMMERCIAL -> R.string.segment_type_commercial
	MediaSegmentType.PREVIEW -> R.string.segment_type_preview
	MediaSegmentType.RECAP -> R.string.segment_type_recap
	MediaSegmentType.OUTRO -> R.string.segment_type_outro
	MediaSegmentType.INTRO -> R.string.segment_type_intro
	else -> R.string.segment_type_unknown
}

/**
 * The colours of the subtitle settings, with "None" first for the outline and the background.
 */
private fun colorOptions(withNone: Boolean) = buildList {
	if (withNone) add(ChoiceOption(NO_COLOR, res(R.string.lbl_none), swatch = NO_COLOR))
	SUBTITLE_COLORS.forEach { (color, name) -> add(ChoiceOption(color, res(name), swatch = color)) }
}

@Suppress("MagicNumber")
private val SUBTITLE_COLORS = listOf(
	0xFFFFFFFFL to R.string.color_white,
	0xFF000000L to R.string.color_black,
	0xFF7F7F7FL to R.string.color_darkgrey,
	0xFFC80000L to R.string.color_red,
	0xFF00C800L to R.string.color_green,
	0xFF0000C8L to R.string.color_blue,
	0xFFEEDC00L to R.string.color_yellow,
	0xFFD60080L to R.string.color_pink,
	0xFF009FDAL to R.string.color_cyan,
)

/**
 * Seconds to rewind when a video resumes, 0 for none.
 */
private val RESUME_PREROLL_SECONDS = listOf(0, 3, 5, 7, 10, 20, 30, 60, 120, 300)

private const val BOLD_WEIGHT = 700
private const val NORMAL_WEIGHT = 400
private const val NO_COLOR = 0x00FFFFFFL
private const val OPAQUE = 0xFF000000L
private const val FULL_ALPHA = 0xFF
private const val PERCENT = 100f
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600
private const val MILLIS_PER_SECOND = 1_000.0
private const val KBIT_PER_MBIT = 1_000.0

/**
 * A colour as ARGB in 32 bits. Colours were saved both as signed and as unsigned numbers.
 */
internal fun argb(stored: Long) = stored and 0xFFFFFFFFL

/**
 * A colour as the player settings save it: the signed 32 bit number.
 */
internal fun storedColor(argb: Long) = argb.toInt().toLong()

/**
 * The opacity of a colour, from 0 to 255.
 */
@Suppress("MagicNumber")
internal fun alpha(argb: Long) = ((argb ushr 24) and 0xFFL).toInt()

@Suppress("MagicNumber")
private fun withAlpha(argb: Long, alpha: Int) = (alpha.toLong() shl 24) or (argb and 0xFFFFFFL)

/**
 * Milliseconds as seconds, like "7.5 s".
 */
internal fun seconds(millis: Int): SettingText = res(R.string.look_settings_seconds, formatNumber(millis / MILLIS_PER_SECOND))

/**
 * A percentage, like "50%".
 */
internal fun percent(value: Int): SettingText = res(R.string.look_settings_percent, value)

/**
 * Seconds as a duration in the largest whole unit, like "2 minutes".
 */
internal fun duration(seconds: Int): SettingText = when {
	seconds < SECONDS_PER_MINUTE -> SettingText.Plural(R.plurals.seconds, seconds)
	seconds < SECONDS_PER_HOUR -> SettingText.Plural(R.plurals.minutes, seconds / SECONDS_PER_MINUTE)
	else -> SettingText.Plural(R.plurals.hours, seconds / SECONDS_PER_HOUR)
}

/**
 * A streaming quality, like "120 Mbit/s", from its key in megabits per second.
 */
private fun bitrate(key: String): SettingText {
	val mbit = key.toDoubleOrNull() ?: return raw(key)
	return if (mbit >= 1.0) res(R.string.bitrate_mbit, mbit) else res(R.string.bitrate_kbit, mbit * KBIT_PER_MBIT)
}

/**
 * A number in the language of the app, with up to two decimals.
 */
internal fun formatNumber(value: Double): String = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(value)
