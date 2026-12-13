package org.jellyfin.androidtv.ui.playback.overlay.look

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import org.jellyfin.androidtv.ui.home.looks.nocturne.NocturneColors
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
import java.util.Locale

private val NocturneWhite = Color(0xFFFFFFFF)
private val NocturneBlack = Color(0xFF000000)
private val NocturneGrey = Color(0xFF9C9CA3)

private object NocturnePlayerText {
	val Series = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Medium,
		fontSize = 13.sp,
		letterSpacing = 3.sp,
		color = NocturneGrey,
	)
	val Title = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = NocturneWhite)
	val Time = TextStyle(fontFamily = LookFonts.Inter, fontSize = 12.sp, color = NocturneGrey)
	val Pill = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp)
	val SkipSeconds = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 7.sp)
	val PanelTitle = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Medium,
		fontSize = 12.sp,
		letterSpacing = 2.sp,
		color = NocturneGrey,
	)
	val Option = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp)
	val Label = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 11.sp)
	val Name = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp)
}

private val NocturneFades = Brush.verticalGradient(
	0f to NocturneColors.Background.copy(alpha = 0.85f),
	0.3f to Color.Transparent,
	0.6f to Color.Transparent,
	1f to NocturneColors.Background.copy(alpha = 0.95f),
)

private val NocturneSideScrim = Brush.horizontalGradient(
	0f to Color.Transparent,
	0.5f to NocturneColors.Background.copy(alpha = 0.4f),
	1f to NocturneColors.Background.copy(alpha = 0.7f),
)

private val NocturneSeekBar = PlayerSeekBarStyle(
	trackHeight = 3.dp,
	focusedTrackHeight = 5.dp,
	played = NocturneWhite,
	buffered = Color(0x66FFFFFF),
	track = Color(0x33FFFFFF),
	knob = NocturneWhite,
	knobSize = 14.dp,
	knobAlwaysShown = true,
	thumbnailShape = RoundedCornerShape(4.dp),
	thumbnailBorder = NocturneWhite,
	thumbnailText = NocturnePlayerText.Time.copy(color = NocturneWhite),
)

private val NocturnePanel = PlayerPanelTheme(
	scrim = NocturneSideScrim,
	title = NocturnePlayerText.PanelTitle,
	option = NocturnePlayerText.Option,
	text = NocturneGrey,
	selectedText = NocturneWhite,
	focusedText = NocturneBlack,
	focusBackground = NocturneWhite,
	focusShape = RoundedCornerShape(18.dp),
	check = NocturneWhite,
	focusedCheck = NocturneBlack,
	panelBackground = NocturneColors.Panel,
	panelWidth = 360.dp,
)

private val NocturneEpisodes = PlayerEpisodesTheme(
	scrim = NocturneSideScrim,
	title = NocturnePlayerText.PanelTitle,
	label = NocturnePlayerText.Label,
	name = NocturnePlayerText.Name,
	text = NocturneGrey,
	focusedText = NocturneBlack,
	placeholder = NocturneColors.Surface,
	shape = RoundedCornerShape(6.dp),
	focusBorder = NocturneWhite,
	focusBorderWidth = 2.dp,
	progress = NocturneWhite,
	progressTrack = Color(0x4DFFFFFF),
	focusBackground = NocturneWhite,
	panelBackground = NocturneColors.Panel,
	panelWidth = 400.dp,
)

private val Margin = 40.dp
private val TopIconButton = 36.dp
private val TopIcon = 22.dp
private val SkipButton = 34.dp
private val SkipIcon = 20.dp
private val PlayButton = 40.dp
private val PlayIcon = 22.dp
private val RoundButtonGap = 18.dp
private val UnderlineHeight = 2.dp
private val UnderlineGap = 6.dp
private val PillHeight = 34.dp
private val PillPadding = 18.dp
private val PillGap = 14.dp
private const val UNDERLINE_WIDTH = 0.8f
private const val NOCTURNE_PLAYER_FADE_MILLIS = 200
private const val NOCTURNE_PLAYER_FOCUS_MILLIS = 150

/**
 * The controls in the Nocturne look, in black and white: the series name in small capitals and the episode at the top
 * left, icons for the audio and subtitles and the settings at the top right, a thin white seek bar with the time
 * played and the length, round buttons to skip back, play and skip forward under it with a purple line under the
 * focused one, and outlined Episodes and Next Episode buttons at the right. The panels open at the right side.
 */
@Composable
internal fun NocturnePlayerControls(
	controller: PlayerLookController,
	media: PlayerMedia,
	controls: PlayerControlsState,
) {
	val thumbnail by controller.thumbnail.collectAsState()
	val audio = remember { FocusRequester() }
	val settings = remember { FocusRequester() }
	val bar = remember { FocusRequester() }
	val back = remember { FocusRequester() }
	val play = remember { FocusRequester() }
	val forward = remember { FocusRequester() }
	val episodes = remember { FocusRequester() }
	val next = remember { FocusRequester() }
	var restore by remember { mutableStateOf<FocusRequester?>(null) }

	AnimatedVisibility(
		visible = controls.visible,
		enter = fadeIn(tween(NOCTURNE_PLAYER_FADE_MILLIS)),
		exit = fadeOut(tween(NOCTURNE_PLAYER_FADE_MILLIS)),
	) {
		val canSkip = media.canSeek
		val hasEpisodes = media.isEpisode && media.seasonId != null && media.seriesId != null
		val hasNext = media.hasNext
		val firstPill = when {
			hasEpisodes -> episodes
			hasNext -> next
			else -> null
		}

		Box(modifier = Modifier.fillMaxSize().background(NocturneFades)) {
			// Series and episode
			Column(
				modifier = Modifier
					.align(Alignment.TopStart)
					.padding(start = Margin, top = 36.dp, end = 160.dp),
			) {
				val series = if (media.isEpisode) media.seriesName else null
				series?.let { name ->
					Text(
						text = name.uppercase(Locale.getDefault()),
						style = NocturnePlayerText.Series,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
					)
					Spacer(Modifier.height(6.dp))
				}
				Text(
					text = nocturneTitle(media),
					style = NocturnePlayerText.Title,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}

			// Audio and subtitles, settings
			Row(
				horizontalArrangement = Arrangement.spacedBy(8.dp),
				modifier = Modifier
					.align(Alignment.TopEnd)
					.padding(end = Margin - 8.dp, top = 32.dp),
			) {
				NocturneIconButton(
					icon = R.drawable.player_ic_subtitles,
					contentDescription = stringResource(R.string.player_audio_subtitles),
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
							down = bar
						},
				)
				NocturneIconButton(
					icon = R.drawable.nocturne_ic_settings,
					contentDescription = stringResource(R.string.lbl_settings),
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
							down = bar
						},
				)
			}

			Column(
				modifier = Modifier
					.align(Alignment.BottomStart)
					.fillMaxWidth()
					.padding(start = Margin, end = Margin, bottom = 14.dp),
			) {
				PlayerSeekBar(
					media = media,
					scrubMs = controls.scrubMs,
					thumbnail = thumbnail,
					style = NocturneSeekBar,
					withHours = false,
					onScrub = controller::scrub,
					onClick = { if (!controller.commitScrub()) controller.playPause() },
					modifier = Modifier
						.focusRequester(bar)
						.focusProperties {
							up = settings
							down = play
						},
				)
				Row(modifier = Modifier.fillMaxWidth()) {
					Text(text = formatPlayerTime(controls.scrubMs ?: media.positionMs), style = NocturnePlayerText.Time)
					Spacer(Modifier.weight(1f))
					Text(text = formatPlayerTime(media.durationMs), style = NocturnePlayerText.Time)
				}
				Spacer(Modifier.height(14.dp))

				Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
					// Skip back, play and pause, skip forward
					Row(horizontalArrangement = Arrangement.spacedBy(RoundButtonGap)) {
						if (canSkip) {
							NocturneRoundButton(
								size = SkipButton,
								onClick = controller::skipBack,
								modifier = Modifier
									.focusRequester(back)
									.focusProperties {
										up = bar
										down = FocusRequester.Cancel
										left = FocusRequester.Cancel
										right = play
									},
							) { color ->
								PlayerSkipIcon(
									forward = false,
									seconds = controller.skipBackMs / MILLIS_PER_SECOND,
									color = color,
									size = SkipIcon,
									textStyle = NocturnePlayerText.SkipSeconds,
								)
							}
						}
						NocturneRoundButton(
							size = PlayButton,
							onClick = controller::playPause,
							modifier = Modifier
								.focusRequester(play)
								.focusProperties {
									up = bar
									down = FocusRequester.Cancel
									left = if (canSkip) back else FocusRequester.Cancel
									right = if (canSkip) forward else firstPill ?: FocusRequester.Cancel
								},
						) { color ->
							PlayerIcon(
								icon = if (media.playing) R.drawable.ic_pause else R.drawable.ic_play,
								color = color,
								size = PlayIcon,
								contentDescription = stringResource(if (media.playing) R.string.lbl_pause else R.string.lbl_play),
							)
						}
						if (canSkip) {
							NocturneRoundButton(
								size = SkipButton,
								onClick = controller::skipForward,
								modifier = Modifier
									.focusRequester(forward)
									.focusProperties {
										up = bar
										down = FocusRequester.Cancel
										left = play
										right = firstPill ?: FocusRequester.Cancel
									},
							) { color ->
								PlayerSkipIcon(
									forward = true,
									seconds = controller.skipForwardMs / MILLIS_PER_SECOND,
									color = color,
									size = SkipIcon,
									textStyle = NocturnePlayerText.SkipSeconds,
								)
							}
						}
					}

					Spacer(Modifier.weight(1f))

					// Episodes, next episode
					Row(horizontalArrangement = Arrangement.spacedBy(PillGap)) {
						val lastRound = if (canSkip) forward else play
						if (hasEpisodes) {
							NocturnePill(
								label = stringResource(R.string.lbl_episodes),
								onClick = {
									restore = episodes
									controller.openPanel(PlayerPanel.EPISODES)
								},
								modifier = Modifier
									.focusRequester(episodes)
									.focusProperties {
										up = bar
										down = FocusRequester.Cancel
										left = lastRound
										right = if (hasNext) next else FocusRequester.Cancel
									},
							)
						}
						if (hasNext) {
							NocturnePill(
								label = stringResource(R.string.lbl_next_episode),
								onClick = controller::playNext,
								modifier = Modifier
									.focusRequester(next)
									.focusProperties {
										up = bar
										down = FocusRequester.Cancel
										left = if (hasEpisodes) episodes else lastRound
										right = FocusRequester.Cancel
									},
							)
						}
					}
				}
			}
		}

		// Play and pause has the focus when the controls open
		LaunchedEffect(controls.opened) {
			if (controls.panel == null) play.awaitRequestFocus()
		}

		// The panels open over the controls: the focus goes back to the button of a panel when it closes
		LaunchedEffect(controls.panel) {
			val target = restore
			if (controls.panel == null && target != null) {
				restore = null
				if (!target.awaitRequestFocus()) play.awaitRequestFocus()
			}
		}
	}

	AnimatedVisibility(
		visible = controls.panel == PlayerPanel.AUDIO_SUBTITLES,
		enter = fadeIn(tween(NOCTURNE_PLAYER_FADE_MILLIS)) + slideInHorizontally { it / 4 },
		exit = fadeOut(tween(NOCTURNE_PLAYER_FADE_MILLIS)) + slideOutHorizontally { it / 4 },
	) {
		PlayerSidePanel(audioSubtitleGroups(controller), NocturnePanel)
	}

	AnimatedVisibility(
		visible = controls.panel == PlayerPanel.SETTINGS,
		enter = fadeIn(tween(NOCTURNE_PLAYER_FADE_MILLIS)) + slideInHorizontally { it / 4 },
		exit = fadeOut(tween(NOCTURNE_PLAYER_FADE_MILLIS)) + slideOutHorizontally { it / 4 },
	) {
		PlayerSidePanel(settingsGroups(controller), NocturnePanel)
	}

	AnimatedVisibility(
		visible = controls.panel == PlayerPanel.EPISODES,
		enter = fadeIn(tween(NOCTURNE_PLAYER_FADE_MILLIS)) + slideInHorizontally { it / 4 },
		exit = fadeOut(tween(NOCTURNE_PLAYER_FADE_MILLIS)) + slideOutHorizontally { it / 4 },
	) {
		PlayerEpisodesList(controller, media.itemId, NocturneEpisodes)
	}
}

private const val MILLIS_PER_SECOND = 1000L

/**
 * "S1 E3: The Long Crossing" for an episode, the name for anything else.
 */
@Composable
private fun nocturneTitle(media: PlayerMedia): String {
	if (!media.isEpisode) return media.title
	val colon = stringResource(R.string.player_episode_colon)
	return playerEpisodeLine(media.episodeLabel(" "), media.episodeName) { label, name -> String.format(colon, label, name) }
		?: media.title
}

/**
 * An icon without a background; with focus it sits in a white circle and turns black.
 */
@Composable
private fun NocturneIconButton(
	@DrawableRes icon: Int,
	contentDescription: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) NocturneWhite else NocturneWhite.copy(alpha = 0f),
		animationSpec = tween(NOCTURNE_PLAYER_FOCUS_MILLIS),
		label = "icon button",
	)
	val content by animateColorAsState(
		targetValue = if (focused) NocturneBlack else NocturneWhite.copy(alpha = 0.9f),
		animationSpec = tween(NOCTURNE_PLAYER_FOCUS_MILLIS),
		label = "icon",
	)

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.size(TopIconButton)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, CircleShape),
	) {
		PlayerIcon(icon = icon, color = content, size = TopIcon, contentDescription = contentDescription)
	}
}

/**
 * A round outlined button; with focus it is solid white with a black icon, and a purple line shows under it.
 */
@Composable
private fun NocturneRoundButton(
	size: Dp,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	content: @Composable (color: Color) -> Unit,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) NocturneWhite else NocturneWhite.copy(alpha = 0f),
		animationSpec = tween(NOCTURNE_PLAYER_FOCUS_MILLIS),
		label = "round button",
	)
	val color by animateColorAsState(
		targetValue = if (focused) NocturneBlack else NocturneWhite,
		animationSpec = tween(NOCTURNE_PLAYER_FOCUS_MILLIS),
		label = "round button icon",
	)

	Column(horizontalAlignment = Alignment.CenterHorizontally) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = modifier
				.size(size)
				.onFocusChanged { focused = it.isFocused }
				.emberClickable(onClick)
				.background(background, CircleShape)
				.border(1.dp, NocturneWhite.copy(alpha = if (focused) 1f else 0.5f), CircleShape),
		) {
			content(color)
		}
		Spacer(Modifier.height(UnderlineGap))
		Box(
			modifier = Modifier
				.width(size * UNDERLINE_WIDTH)
				.height(UnderlineHeight)
				.background(if (focused) NocturneColors.Accent else Color.Transparent, RoundedCornerShape(1.dp)),
		)
	}
}

/**
 * A pill with a thin outline; with focus it is solid white with black text.
 */
@Composable
private fun NocturnePill(
	label: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) NocturneWhite else NocturneWhite.copy(alpha = 0f),
		animationSpec = tween(NOCTURNE_PLAYER_FOCUS_MILLIS),
		label = "pill",
	)
	val content by animateColorAsState(
		targetValue = if (focused) NocturneBlack else NocturneWhite,
		animationSpec = tween(NOCTURNE_PLAYER_FOCUS_MILLIS),
		label = "pill text",
	)
	val shape = RoundedCornerShape(PillHeight / 2)

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.height(PillHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, shape)
			.border(1.dp, NocturneWhite.copy(alpha = if (focused) 1f else 0.4f), shape)
			.padding(horizontal = PillPadding),
	) {
		Text(text = label, style = NocturnePlayerText.Pill, color = content, maxLines = 1)
	}
}
