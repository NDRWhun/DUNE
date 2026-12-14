package org.jellyfin.androidtv.ui.playback.overlay.look

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable
import org.jellyfin.androidtv.ui.home.looks.lumina.LuminaColors
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus

private object LuminaPlayerText {
	private val Font = LookFonts.NunitoSans

	val Title = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = LuminaColors.TextPrimary)
	val Episode = TextStyle(fontFamily = Font, fontSize = 15.sp, color = LuminaColors.SmallLabel)
	val Time = TextStyle(fontFamily = Font, fontSize = 13.sp, color = LuminaColors.TextPrimary)
	val PanelTitle = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = LuminaColors.TextPrimary)
	val Option = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 16.sp)
}

private val LuminaFades = Brush.verticalGradient(
	0f to LuminaColors.Background.copy(alpha = 0.8f),
	0.28f to Color.Transparent,
	0.55f to Color.Transparent,
	1f to LuminaColors.Background.copy(alpha = 0.92f),
)

private val LuminaSeekBar = PlayerSeekBarStyle(
	trackHeight = 4.dp,
	focusedTrackHeight = 6.dp,
	played = LuminaColors.TextPrimary,
	buffered = Color(0x80FFFFFF),
	track = LuminaColors.ProgressTrack,
	knob = LuminaColors.TextPrimary,
	knobSize = 16.dp,
	knobAlwaysShown = true,
	knobGlow = LuminaColors.TextPrimary,
	thumbnailShape = RoundedCornerShape(6.dp),
	thumbnailBorder = LuminaColors.TextPrimary,
	thumbnailText = LuminaPlayerText.Time,
)

private val LuminaPanel = PlayerPanelTheme(
	scrim = Brush.verticalGradient(
		listOf(LuminaColors.Background.copy(alpha = 0.9f), LuminaColors.Background.copy(alpha = 0.96f)),
	),
	title = LuminaPlayerText.PanelTitle,
	option = LuminaPlayerText.Option,
	text = LuminaColors.TextSecondary,
	selectedText = LuminaColors.TextPrimary,
	focusedText = LuminaColors.Background,
	focusBackground = LuminaColors.TextPrimary,
	focusShape = RoundedCornerShape(8.dp),
	check = LuminaColors.SmallLabel,
	focusedCheck = LuminaColors.Background,
	columnWidth = 260.dp,
	columnGap = 40.dp,
)

private val TopButtonSize = 40.dp
private val TopButtonIcon = 20.dp
private val TopButtonGap = 20.dp
private val SideButtonSize = 48.dp
private val SideButtonIcon = 24.dp
private val PlayButtonSize = 62.dp
private val PlayButtonIcon = 30.dp
private val CenterButtonGap = 28.dp
private val Margin = 48.dp
private const val GLOW_STEPS = 3
private const val GLOW_ALPHA = 0.12f
private const val GLOW_GROWTH = 0.12f
private const val LUMINA_PLAYER_FADE_MILLIS = 200
private const val LUMINA_PLAYER_FOCUS_MILLIS = 150

/**
 * The controls in the Lumina look: deep blue fades at the top and the bottom, the title at the top left with round
 * buttons for the audio and subtitles and the settings at the top right, Restart, Play and Next Episode in the
 * middle, and a white seek bar with the time played and left.
 */
@Composable
internal fun LuminaPlayerControls(
	controller: PlayerLookController,
	media: PlayerMedia,
	controls: PlayerControlsState,
) {
	val thumbnail by controller.thumbnail.collectAsState()
	val audio = remember { FocusRequester() }
	val settings = remember { FocusRequester() }
	val restart = remember { FocusRequester() }
	val play = remember { FocusRequester() }
	val next = remember { FocusRequester() }
	val bar = remember { FocusRequester() }
	var restore by remember { mutableStateOf<FocusRequester?>(null) }

	AnimatedVisibility(
		visible = controls.visible && controls.panel == null,
		enter = fadeIn(tween(LUMINA_PLAYER_FADE_MILLIS)),
		exit = fadeOut(tween(LUMINA_PLAYER_FADE_MILLIS)),
	) {
		val hasRestart = media.canSeek
		val hasNext = media.hasNext

		Box(modifier = Modifier.fillMaxSize().background(LuminaFades)) {
			// Title
			Column(
				modifier = Modifier
					.align(Alignment.TopStart)
					.padding(start = Margin, top = 40.dp, end = 200.dp),
			) {
				Text(text = media.title, style = LuminaPlayerText.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
				luminaEpisodeLine(media)?.let { line ->
					Spacer(Modifier.height(4.dp))
					Text(text = line, style = LuminaPlayerText.Episode, maxLines = 1, overflow = TextOverflow.Ellipsis)
				}
			}

			// Audio and subtitles, settings
			Row(
				horizontalArrangement = Arrangement.spacedBy(TopButtonGap),
				modifier = Modifier
					.align(Alignment.TopEnd)
					.padding(end = Margin, top = 40.dp),
			) {
				LuminaRoundButton(
					icon = R.drawable.player_ic_subtitles,
					contentDescription = stringResource(R.string.player_audio_subtitles),
					size = TopButtonSize,
					iconSize = TopButtonIcon,
					onClick = {
						restore = audio
						controller.openPanel(PlayerPanel.AUDIO_SUBTITLES)
					},
					modifier = Modifier
						.focusRequester(audio)
						.focusProperties {
							up = FocusRequester.Cancel
							left = FocusRequester.Cancel
							right = settings
							down = play
						},
				)
				LuminaRoundButton(
					icon = R.drawable.lumina_ic_settings,
					contentDescription = stringResource(R.string.lbl_settings),
					size = TopButtonSize,
					iconSize = TopButtonIcon,
					onClick = {
						restore = settings
						controller.openPanel(PlayerPanel.SETTINGS)
					},
					modifier = Modifier
						.focusRequester(settings)
						.focusProperties {
							up = FocusRequester.Cancel
							left = audio
							right = FocusRequester.Cancel
							down = play
						},
				)
			}

			Column(
				modifier = Modifier
					.align(Alignment.BottomCenter)
					.fillMaxWidth()
					.padding(start = Margin, end = Margin, bottom = 36.dp),
			) {
				// Restart, play and pause, next episode
				Row(
					verticalAlignment = Alignment.CenterVertically,
					horizontalArrangement = Arrangement.spacedBy(CenterButtonGap, Alignment.CenterHorizontally),
					modifier = Modifier.fillMaxWidth(),
				) {
					if (hasRestart) {
						LuminaRoundButton(
							icon = R.drawable.player_ic_replay,
							contentDescription = stringResource(R.string.player_restart),
							size = SideButtonSize,
							iconSize = SideButtonIcon,
							onClick = controller::restart,
							modifier = Modifier
								.focusRequester(restart)
								.focusProperties {
									up = settings
									down = bar
									left = FocusRequester.Cancel
									right = play
								},
						)
					}
					LuminaRoundButton(
						icon = if (media.playing) R.drawable.ic_pause else R.drawable.lumina_ic_play,
						contentDescription = stringResource(if (media.playing) R.string.lbl_pause else R.string.lbl_play),
						size = PlayButtonSize,
						iconSize = PlayButtonIcon,
						onClick = controller::playPause,
						modifier = Modifier
							.focusRequester(play)
							.focusProperties {
								up = settings
								down = bar
								left = if (hasRestart) restart else FocusRequester.Cancel
								right = if (hasNext) next else FocusRequester.Cancel
							},
					)
					if (hasNext) {
						LuminaRoundButton(
							icon = R.drawable.ic_skip_next,
							contentDescription = stringResource(R.string.lbl_next_episode),
							size = SideButtonSize,
							iconSize = SideButtonIcon,
							onClick = controller::playNext,
							modifier = Modifier
								.focusRequester(next)
								.focusProperties {
									up = settings
									down = bar
									left = play
									right = FocusRequester.Cancel
								},
						)
					}
				}
				Spacer(Modifier.height(20.dp))

				PlayerSeekBar(
					media = media,
					scrubMs = controls.scrubMs,
					thumbnail = thumbnail,
					style = LuminaSeekBar,
					withHours = true,
					onScrub = controller::scrub,
					onClick = { if (!controller.commitScrub()) controller.playPause() },
					modifier = Modifier
						.focusRequester(bar)
						.focusProperties {
							up = play
							down = FocusRequester.Cancel
						},
				)

				val position = controls.scrubMs ?: media.positionMs
				Row(modifier = Modifier.fillMaxWidth()) {
					Text(text = formatPlayerTime(position, withHours = true), style = LuminaPlayerText.Time)
					Spacer(Modifier.weight(1f))
					Text(
						text = "-" + formatPlayerTime(remainingMillis(position, media.durationMs), withHours = true),
						style = LuminaPlayerText.Time,
					)
				}
			}
		}

		// Play and pause has the focus when the controls open, the button of a panel when it closes
		LaunchedEffect(controls.opened) {
			val restored = restore?.awaitRequestFocus() ?: false
			restore = null
			if (!restored) play.awaitRequestFocus()
		}
	}

	AnimatedVisibility(
		visible = controls.panel == PlayerPanel.AUDIO_SUBTITLES,
		enter = fadeIn(tween(LUMINA_PLAYER_FADE_MILLIS)),
		exit = fadeOut(tween(LUMINA_PLAYER_FADE_MILLIS)),
	) {
		PlayerColumnsPanel(audioSubtitleGroups(controller), LuminaPanel)
	}

	AnimatedVisibility(
		visible = controls.panel == PlayerPanel.SETTINGS,
		enter = fadeIn(tween(LUMINA_PLAYER_FADE_MILLIS)),
		exit = fadeOut(tween(LUMINA_PLAYER_FADE_MILLIS)),
	) {
		PlayerColumnsPanel(settingsGroups(controller), LuminaPanel)
	}
}

/**
 * "S1:E3 The Long Crossing" for an episode, null for anything else.
 */
@Composable
private fun luminaEpisodeLine(media: PlayerMedia): String? {
	if (!media.isEpisode) return null
	return playerEpisodeLine(media.episodeLabel(":"), media.episodeName) { label, name -> "$label $name" }
}

/**
 * A round see-through button with a white icon; with focus it is solid white with a dark icon, and softly glows.
 */
@Composable
private fun LuminaRoundButton(
	@DrawableRes icon: Int,
	contentDescription: String,
	size: Dp,
	iconSize: Dp,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) LuminaColors.TextPrimary else LuminaColors.Button,
		animationSpec = tween(LUMINA_PLAYER_FOCUS_MILLIS),
		label = "button",
	)
	val content by animateColorAsState(
		targetValue = if (focused) LuminaColors.Background else LuminaColors.TextPrimary,
		animationSpec = tween(LUMINA_PLAYER_FOCUS_MILLIS),
		label = "button icon",
	)
	val glow by animateFloatAsState(
		targetValue = if (focused) 1f else 0f,
		animationSpec = tween(LUMINA_PLAYER_FOCUS_MILLIS),
		label = "button glow",
	)

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.size(size)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.drawBehind {
				if (glow > 0f) {
					val radius = this.size.minDimension / 2
					for (step in GLOW_STEPS downTo 1) {
						drawCircle(
							color = LuminaColors.TextPrimary,
							radius = radius * (1 + GLOW_GROWTH * step),
							alpha = GLOW_ALPHA * glow,
						)
					}
				}
			}
			.background(background, CircleShape),
	) {
		PlayerIcon(icon = icon, color = content, size = iconSize, contentDescription = contentDescription)
	}
}
