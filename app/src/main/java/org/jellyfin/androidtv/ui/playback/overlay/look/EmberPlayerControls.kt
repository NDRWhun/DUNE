package org.jellyfin.androidtv.ui.playback.overlay.look

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.ember.EmberColors
import org.jellyfin.androidtv.ui.home.looks.ember.EmberDimens
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus

private object EmberPlayerText {
	val Title = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = EmberColors.TextPrimary)
	val Episode = TextStyle(fontFamily = LookFonts.Inter, fontSize = 14.sp, color = EmberColors.TextSecondary)
	val Time = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = EmberColors.TextPrimary)
	val Button = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = EmberColors.TextPrimary)
	val Watching = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = EmberColors.TextSecondary)
	val PausedTitle = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = EmberColors.TextPrimary)
	val PausedEpisode = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = EmberColors.TextPrimary)
	val Overview = TextStyle(fontFamily = LookFonts.Inter, fontSize = 14.sp, lineHeight = 20.sp, color = EmberColors.Synopsis)
	val PanelTitle = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = EmberColors.TextPrimary)
	val Option = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 16.sp)
	val Label = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp)
	val Name = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp)
}

private val EmberBuffered = Color(0xFF8C8C8C)
private val EmberRemaining = Color(0xFF4D4D4D)
private val EmberPausedDim = Color(0x99000000)

private val EmberBottomFade = Brush.verticalGradient(
	0f to Color.Transparent,
	0.5f to Color.Transparent,
	0.78f to Color.Black.copy(alpha = 0.65f),
	1f to Color.Black.copy(alpha = 0.92f),
)

private val EmberSeekBar = PlayerSeekBarStyle(
	trackHeight = 3.dp,
	focusedTrackHeight = 5.dp,
	played = EmberColors.Accent,
	buffered = EmberBuffered,
	track = EmberRemaining,
	knob = EmberColors.Accent,
	knobSize = 14.dp,
	knobAlwaysShown = false,
	rounded = false,
	thumbnailShape = RoundedCornerShape(2.dp),
	thumbnailBorder = EmberColors.TextPrimary,
	thumbnailText = EmberPlayerText.Time,
)

private val EmberPanel = PlayerPanelTheme(
	scrim = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.92f))),
	title = EmberPlayerText.PanelTitle,
	option = EmberPlayerText.Option,
	text = EmberColors.TextSecondary,
	selectedText = EmberColors.TextPrimary,
	focusedText = EmberColors.TextPrimary,
	focusBackground = Color(0x26FFFFFF),
	focusShape = RoundedCornerShape(2.dp),
	focusScale = 1.04f,
	check = EmberColors.TextPrimary,
	focusedCheck = EmberColors.TextPrimary,
	columnWidth = 320.dp,
	columnGap = 96.dp,
)

private val EmberEpisodes = PlayerEpisodesTheme(
	scrim = Brush.verticalGradient(
		0f to Color.Black.copy(alpha = 0.35f),
		0.45f to Color.Black.copy(alpha = 0.8f),
		1f to Color.Black.copy(alpha = 0.95f),
	),
	title = EmberPlayerText.PanelTitle,
	label = EmberPlayerText.Label,
	name = EmberPlayerText.Name,
	text = EmberColors.TextSecondary,
	focusedText = EmberColors.TextPrimary,
	placeholder = EmberColors.Placeholder,
	shape = RoundedCornerShape(EmberDimens.TileRadius),
	focusBorder = EmberColors.TextPrimary,
	focusBorderWidth = 2.dp,
	focusScale = 1.04f,
	progress = EmberColors.Accent,
	progressTrack = EmberColors.ProgressTrack,
)

private val ButtonGap = 36.dp
private val ButtonIconSize = 20.dp
private val ButtonIconGap = 8.dp
private val PlayIconSize = 20.dp
private val PlayIconGap = 14.dp
private const val BUTTON_ALPHA = 0.7f
private const val BUTTON_FOCUS_SCALE = 1.08f
private const val EMBER_PLAYER_FADE_MILLIS = 200
private const val EMBER_PLAYER_FOCUS_MILLIS = 150

/**
 * The controls in the Ember look: the title and the episode at the bottom left over a dark fade, a thin red seek bar
 * with the time left, and a row of text buttons under it.
 */
@Composable
internal fun EmberPlayerControls(
	controller: PlayerLookController,
	media: PlayerMedia,
	controls: PlayerControlsState,
) {
	val thumbnail by controller.thumbnail.collectAsState()
	val bar = remember { FocusRequester() }
	val requesters = remember { EmberRequesters() }
	var restore by remember { mutableStateOf<FocusRequester?>(null) }

	// The panels take the whole screen, the controls make room for them
	AnimatedVisibility(
		visible = controls.visible && controls.panel == null,
		enter = fadeIn(tween(EMBER_PLAYER_FADE_MILLIS)),
		exit = fadeOut(tween(EMBER_PLAYER_FADE_MILLIS)),
	) {
		val buttons = emberButtons(controller, media, requesters) { requester -> restore = requester }
		val firstButton = buttons.firstOrNull()?.requester

		Box(modifier = Modifier.fillMaxSize().background(EmberBottomFade)) {
			Column(
				modifier = Modifier
					.align(Alignment.BottomStart)
					.fillMaxWidth()
					.padding(start = EmberDimens.Margin, end = EmberDimens.Margin, bottom = 22.dp),
			) {
				Text(
					text = media.title,
					style = EmberPlayerText.Title,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
				emberEpisodeLine(media)?.let { line ->
					Spacer(Modifier.height(4.dp))
					Text(text = line, style = EmberPlayerText.Episode, maxLines = 1, overflow = TextOverflow.Ellipsis)
				}
				Spacer(Modifier.height(18.dp))

				Row(verticalAlignment = Alignment.CenterVertically) {
					PlayerIcon(
						icon = if (media.playing) R.drawable.ic_pause else R.drawable.ic_play,
						color = EmberColors.TextPrimary,
						size = PlayIconSize,
					)
					Spacer(Modifier.width(PlayIconGap))
					PlayerSeekBar(
						media = media,
						scrubMs = controls.scrubMs,
						thumbnail = thumbnail,
						style = EmberSeekBar,
						withHours = false,
						onScrub = controller::scrub,
						onClick = { if (!controller.commitScrub()) controller.playPause() },
						modifier = Modifier
							.weight(1f)
							.focusRequester(bar)
							.focusProperties {
								up = FocusRequester.Cancel
								down = firstButton ?: FocusRequester.Cancel
							},
					)
					Spacer(Modifier.width(16.dp))
					Text(
						text = formatPlayerTime(remainingMillis(controls.scrubMs ?: media.positionMs, media.durationMs)),
						style = EmberPlayerText.Time,
					)
				}
				Spacer(Modifier.height(12.dp))

				Row(
					horizontalArrangement = Arrangement.spacedBy(ButtonGap),
					modifier = Modifier
						.padding(start = PlayIconSize + PlayIconGap)
						.focusGroup(),
				) {
					buttons.forEachIndexed { index, button ->
						EmberTextButton(
							icon = button.icon,
							label = button.label,
							onClick = button.onClick,
							modifier = Modifier
								.focusRequester(button.requester)
								.focusProperties {
									up = bar
									down = FocusRequester.Cancel
									if (index == 0) left = FocusRequester.Cancel
									if (index == buttons.lastIndex) right = FocusRequester.Cancel
								},
						)
					}
				}
			}
		}

		// The seek bar has the focus when the controls open, the button of a panel when it closes
		LaunchedEffect(controls.opened) {
			val restored = restore?.awaitRequestFocus() ?: false
			restore = null
			if (!restored) bar.awaitRequestFocus()
		}
	}

	AnimatedVisibility(
		visible = controls.panel == PlayerPanel.AUDIO_SUBTITLES,
		enter = fadeIn(tween(EMBER_PLAYER_FADE_MILLIS)),
		exit = fadeOut(tween(EMBER_PLAYER_FADE_MILLIS)),
	) {
		PlayerColumnsPanel(audioSubtitleGroups(controller), EmberPanel)
	}

	AnimatedVisibility(
		visible = controls.panel == PlayerPanel.SPEED,
		enter = fadeIn(tween(EMBER_PLAYER_FADE_MILLIS)),
		exit = fadeOut(tween(EMBER_PLAYER_FADE_MILLIS)),
	) {
		EmberSpeedPanel(speedOptions(controller))
	}

	AnimatedVisibility(
		visible = controls.panel == PlayerPanel.EPISODES,
		enter = fadeIn(tween(EMBER_PLAYER_FADE_MILLIS)),
		exit = fadeOut(tween(EMBER_PLAYER_FADE_MILLIS)),
	) {
		PlayerEpisodesRow(controller, media.itemId, EmberEpisodes)
	}

	AnimatedVisibility(
		visible = controls.pausedInfo,
		enter = fadeIn(tween(EMBER_PLAYER_FADE_MILLIS * 2)),
		exit = fadeOut(tween(EMBER_PLAYER_FADE_MILLIS)),
	) {
		EmberPausedInfo(media)
	}
}

/**
 * A button of the row under the seek bar.
 */
private class EmberButton(
	@DrawableRes val icon: Int,
	val label: String,
	val requester: FocusRequester,
	val onClick: () -> Unit,
)

/**
 * The focus of the buttons under the seek bar. They are kept while the controls are hidden, for the focus to come
 * back to the button of a panel when it closes.
 */
private class EmberRequesters {
	val episodes = FocusRequester()
	val next = FocusRequester()
	val audio = FocusRequester()
	val speed = FocusRequester()
}

/**
 * The buttons under the seek bar: Episodes for an episode, Next Episode when something plays after it, Audio &
 * Subtitles and Speed. [onOpen] gets the button of a panel that opens, for the focus to come back to it.
 */
@Composable
private fun emberButtons(
	controller: PlayerLookController,
	media: PlayerMedia,
	requesters: EmberRequesters,
	onOpen: (FocusRequester) -> Unit,
): List<EmberButton> {
	val episodes = requesters.episodes
	val next = requesters.next
	val audio = requesters.audio
	val speed = requesters.speed

	return buildList {
		if (media.isEpisode && media.seasonId != null && media.seriesId != null) {
			add(EmberButton(R.drawable.player_ic_episodes, stringResource(R.string.lbl_episodes), episodes) {
				onOpen(episodes)
				controller.openPanel(PlayerPanel.EPISODES)
			})
		}
		if (media.hasNext) {
			add(EmberButton(R.drawable.ic_skip_next, stringResource(R.string.lbl_next_episode), next) {
				controller.playNext()
			})
		}
		add(EmberButton(R.drawable.ic_subtitles, stringResource(R.string.player_audio_subtitles), audio) {
			onOpen(audio)
			controller.openPanel(PlayerPanel.AUDIO_SUBTITLES)
		})
		if (media.canSeek) {
			add(EmberButton(R.drawable.player_ic_speed, stringResource(R.string.player_speed), speed) {
				onOpen(speed)
				controller.openPanel(PlayerPanel.SPEED)
			})
		}
	}
}

/**
 * An icon and a label without a box: grey, and white and a little larger with focus.
 */
@Composable
private fun EmberTextButton(
	@DrawableRes icon: Int,
	label: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val alpha by animateFloatAsState(
		targetValue = if (focused) 1f else BUTTON_ALPHA,
		animationSpec = tween(EMBER_PLAYER_FOCUS_MILLIS),
		label = "button alpha",
	)
	val scale by animateFloatAsState(
		targetValue = if (focused) BUTTON_FOCUS_SCALE else 1f,
		animationSpec = tween(EMBER_PLAYER_FOCUS_MILLIS),
		label = "button scale",
	)

	Row(
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(ButtonIconGap),
		modifier = modifier
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.graphicsLayer {
				this.alpha = alpha
				scaleX = scale
				scaleY = scale
				transformOrigin = TransformOrigin(0f, 0.5f)
			}
			.padding(vertical = 6.dp),
	) {
		PlayerIcon(icon = icon, color = EmberColors.TextPrimary, size = ButtonIconSize)
		Text(text = label, style = EmberPlayerText.Button, maxLines = 1)
	}
}

/**
 * "S1:E3 “The Long Crossing”" for an episode, null for anything else.
 */
@Composable
private fun emberEpisodeLine(media: PlayerMedia): String? {
	if (!media.isEpisode) return null
	val label = media.episodeLabel(":")
	val quoted = stringResource(R.string.player_episode_quoted)
	return playerEpisodeLine(label, media.episodeName) { episode, name -> String.format(quoted, episode, name) }
}

private val SpeedDot = 12.dp
private val SpeedDotSelected = 18.dp
private val SpeedLine = 2.dp
private val SpeedOptionWidth = 96.dp

/**
 * The speeds on a line at the bottom of the screen, the chosen one with a red dot.
 */
@Composable
private fun EmberSpeedPanel(options: List<PlayerOption>) {
	val requesters = remember(options.size) { List(options.size) { FocusRequester() } }

	Box(
		modifier = Modifier
			.fillMaxSize()
			.background(EmberEpisodes.scrim),
	) {
		Column(
			horizontalAlignment = Alignment.CenterHorizontally,
			modifier = Modifier
				.align(Alignment.BottomCenter)
				.padding(bottom = 64.dp),
		) {
			Text(
				text = stringResource(R.string.lbl_playback_speed),
				style = EmberPlayerText.PanelTitle,
				modifier = Modifier.padding(bottom = 28.dp),
			)
			Row(
				modifier = Modifier
					.focusGroup()
					.drawBehind {
						// The line through the dots, from the first dot to the last
						val y = SpeedDotSelected.toPx() / 2
						val inset = SpeedOptionWidth.toPx() / 2
						drawLine(
							color = EmberRemaining,
							start = Offset(inset, y),
							end = Offset(size.width - inset, y),
							strokeWidth = SpeedLine.toPx(),
						)
					},
			) {
				options.forEachIndexed { index, option ->
					EmberSpeedOption(
						option = option,
						modifier = Modifier
							.focusRequester(requesters[index])
							.focusProperties {
								up = FocusRequester.Cancel
								down = FocusRequester.Cancel
								if (index == 0) left = FocusRequester.Cancel
								if (index == options.lastIndex) right = FocusRequester.Cancel
							},
					)
				}
			}
		}
	}

	if (options.isNotEmpty()) InitialFocus(requesters[options.indexOfFirst { it.selected }.coerceAtLeast(0)])
}

@Composable
private fun EmberSpeedOption(option: PlayerOption, modifier: Modifier = Modifier) {
	var focused by remember { mutableStateOf(false) }
	val scale by animateFloatAsState(
		targetValue = if (focused) BUTTON_FOCUS_SCALE else 1f,
		animationSpec = tween(EMBER_PLAYER_FOCUS_MILLIS),
		label = "speed scale",
	)

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = modifier
			.width(SpeedOptionWidth)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(option.onClick),
	) {
		Box(contentAlignment = Alignment.Center, modifier = Modifier.size(SpeedDotSelected)) {
			Box(
				modifier = Modifier
					.size(if (option.selected) SpeedDotSelected else SpeedDot)
					.background(
						color = when {
							option.selected -> EmberColors.Accent
							focused -> EmberColors.TextPrimary
							else -> EmberColors.TextSecondary
						},
						shape = CircleShape,
					),
			)
		}
		Text(
			text = option.label,
			style = EmberPlayerText.Option,
			color = if (focused || option.selected) EmberColors.TextPrimary else EmberColors.TextSecondary,
			maxLines = 1,
			modifier = Modifier
				.padding(top = 10.dp)
				.graphicsLayer {
					scaleX = scale
					scaleY = scale
				},
		)
	}
}

private val PausedInfoWidth = 440.dp

/**
 * What plays, over the dimmed video after it stayed paused for a moment. Any key goes back to the video.
 */
@Composable
private fun EmberPausedInfo(media: PlayerMedia) {
	Box(
		modifier = Modifier
			.fillMaxSize()
			.background(EmberPausedDim),
	) {
		Column(
			verticalArrangement = Arrangement.spacedBy(8.dp),
			modifier = Modifier
				.align(Alignment.CenterStart)
				.padding(start = EmberDimens.Margin)
				.width(PausedInfoWidth),
		) {
			Text(text = stringResource(R.string.player_watching), style = EmberPlayerText.Watching)
			Text(text = media.title, style = EmberPlayerText.PausedTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
			emberEpisodeLine(media)?.let { line ->
				Text(text = line, style = EmberPlayerText.PausedEpisode, maxLines = 1, overflow = TextOverflow.Ellipsis)
			}
			media.overview?.let { overview ->
				Text(
					text = overview,
					style = EmberPlayerText.Overview,
					maxLines = 4,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.padding(top = 8.dp),
				)
			}
		}
	}
}
