package org.jellyfin.androidtv.ui.playback.overlay.look

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.lumina.LuminaColors
import org.jellyfin.androidtv.ui.home.looks.nocturne.NocturneColors
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.sdk.model.api.MediaSegmentType
import java.util.Locale

/**
 * The label of the skip prompt for a kind of segment: "Skip Intro", "Skip Credits" and so on, or "Skip".
 */
@StringRes
internal fun skipPromptLabel(type: MediaSegmentType?): Int = when (type) {
	MediaSegmentType.INTRO -> R.string.player_skip_intro
	MediaSegmentType.OUTRO -> R.string.player_skip_credits
	MediaSegmentType.RECAP -> R.string.player_skip_recap
	MediaSegmentType.PREVIEW -> R.string.player_skip_preview
	MediaSegmentType.COMMERCIAL -> R.string.player_skip_commercial
	else -> R.string.segment_action_skip
}

private val PromptMargin = 48.dp
private val PromptBottom = 56.dp
private const val SKIP_PROMPT_FADE_MILLIS = 250

/**
 * The skip prompt (skip intro and the like) in the style of a look, at the bottom right of the video. It only shows
 * while the controls are hidden, and OK skips: it is drawn as the button OK presses.
 */
@Composable
internal fun PlayerLookSkipPrompt(
	visible: Boolean,
	style: HomeStyle,
	type: MediaSegmentType?,
) {
	val label = stringResource(skipPromptLabel(type))

	Box(
		contentAlignment = Alignment.BottomEnd,
		modifier = Modifier
			.fillMaxSize()
			.padding(end = PromptMargin, bottom = PromptBottom),
	) {
		AnimatedVisibility(
			visible = visible,
			enter = fadeIn(tween(SKIP_PROMPT_FADE_MILLIS)),
			exit = fadeOut(tween(SKIP_PROMPT_FADE_MILLIS)),
		) {
			when (style) {
				HomeStyle.EMBER -> EmberSkipPrompt(label)
				HomeStyle.LUMINA -> LuminaSkipPrompt(label)
				HomeStyle.NOCTURNE -> NocturneSkipPrompt(label)
				HomeStyle.CLASSIC -> Unit
			}
		}
	}
}

private val EmberPromptShape = RoundedCornerShape(2.dp)
private val EmberPromptText = TextStyle(
	fontFamily = LookFonts.Inter,
	fontWeight = FontWeight.Bold,
	fontSize = 16.sp,
	color = Color.White,
)

/**
 * Square corners and a white outline over a dark fill.
 */
@Composable
private fun EmberSkipPrompt(label: String) {
	Box(
		modifier = Modifier
			.background(Color.Black.copy(alpha = 0.5f), EmberPromptShape)
			.border(2.dp, Color.White, EmberPromptShape)
			.padding(horizontal = 22.dp, vertical = 10.dp),
	) {
		Text(text = label, style = EmberPromptText, maxLines = 1)
	}
}

private val LuminaPromptShape = RoundedCornerShape(4.dp)
private val LuminaPromptText = TextStyle(
	fontFamily = LookFonts.NunitoSans,
	fontWeight = FontWeight.Bold,
	fontSize = 14.sp,
	letterSpacing = 2.sp,
	color = LuminaColors.TextPrimary,
)

/**
 * Rounded corners, a see-through fill and border, and the label in spaced capitals.
 */
@Composable
private fun LuminaSkipPrompt(label: String) {
	Box(
		modifier = Modifier
			.background(LuminaColors.Button, LuminaPromptShape)
			.border(1.5.dp, Color.White.copy(alpha = 0.6f), LuminaPromptShape)
			.padding(horizontal = 24.dp, vertical = 12.dp),
	) {
		Text(text = label.uppercase(Locale.getDefault()), style = LuminaPromptText, maxLines = 1)
	}
}

private val NocturnePromptShape = RoundedCornerShape(50)
private val NocturnePromptText = TextStyle(
	fontFamily = LookFonts.Inter,
	fontWeight = FontWeight.Medium,
	fontSize = 15.sp,
	color = Color.White,
)

/**
 * A dark pill with a thin border.
 */
@Composable
private fun NocturneSkipPrompt(label: String) {
	Box(
		modifier = Modifier
			.background(NocturneColors.Background.copy(alpha = 0.85f), NocturnePromptShape)
			.border(1.dp, Color.White.copy(alpha = 0.35f), NocturnePromptShape)
			.padding(horizontal = 22.dp, vertical = 10.dp),
	) {
		Text(text = label, style = NocturnePromptText, maxLines = 1)
	}
}
