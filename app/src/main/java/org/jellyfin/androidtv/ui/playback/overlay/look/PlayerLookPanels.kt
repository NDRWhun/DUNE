package org.jellyfin.androidtv.ui.playback.overlay.look

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.constant.getQualityProfiles
import org.jellyfin.androidtv.preference.constant.ZoomMode
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LOOK_META_SEPARATOR
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.runtimeText
import org.jellyfin.androidtv.ui.playback.VideoSpeedController
import java.util.UUID

/**
 * An option of a panel, like an audio track or a speed.
 */
@Immutable
internal class PlayerOption(
	val label: String,
	val selected: Boolean,
	val onClick: () -> Unit,
)

/**
 * The options of a panel under a title, like the audio tracks.
 */
@Immutable
internal class PlayerOptionGroup(
	val title: String,
	val options: List<PlayerOption>,
)

/**
 * How a look draws its option panels.
 */
@Immutable
internal data class PlayerPanelTheme(
	val scrim: Brush,
	val title: TextStyle,
	val option: TextStyle,
	val text: Color,
	val selectedText: Color,
	val focusedText: Color,
	val focusBackground: Color,
	val focusShape: Shape,
	val focusScale: Float = 1f,
	val check: Color,
	val focusedCheck: Color,
	val columnWidth: Dp = 300.dp,
	val columnGap: Dp = 64.dp,
	/**
	 * The background of a panel at the side of the screen.
	 */
	val panelBackground: Color = Color.Transparent,
	val panelWidth: Dp = 360.dp,
)

private val OptionHeight = 40.dp
private val OptionPaddingHorizontal = 12.dp
private val OptionPaddingVertical = 6.dp
private val CheckSize = 20.dp
private val CheckGap = 12.dp
private val TitleGap = 16.dp
private val GroupGap = 24.dp
private val ColumnsPadding = PaddingValues(horizontal = 48.dp, vertical = 64.dp)
private val SidePanelPadding = PaddingValues(horizontal = 24.dp, vertical = 36.dp)
private const val PANEL_FOCUS_MILLIS = 150

/**
 * The audio tracks and the subtitles, with "None" to turn the subtitles off.
 */
@Composable
internal fun audioSubtitleGroups(controller: PlayerLookController): List<PlayerOptionGroup> {
	val tracks by controller.tracks.collectAsState()

	val audio = tracks.audio.map { track ->
		PlayerOption(
			label = track.title.ifBlank { stringResource(R.string.player_track_unnamed, track.index) },
			selected = track.index == tracks.audioIndex,
			onClick = { controller.selectAudio(track.index) },
		)
	}
	val subtitles = listOf(
		PlayerOption(
			label = stringResource(R.string.lbl_none),
			selected = tracks.subtitleIndex == -1,
			onClick = { controller.selectSubtitles(-1) },
		)
	) + tracks.subtitles.map { track ->
		PlayerOption(
			label = track.title.ifBlank { stringResource(R.string.player_track_unnamed, track.index) },
			selected = track.index == tracks.subtitleIndex,
			onClick = { controller.selectSubtitles(track.index) },
		)
	}

	return listOf(
		PlayerOptionGroup(stringResource(R.string.audio), audio),
		PlayerOptionGroup(stringResource(R.string.subtitles), subtitles),
	)
}

/**
 * The playback speeds, with "Normal" next to 1×.
 */
@Composable
internal fun speedOptions(controller: PlayerLookController): List<PlayerOption> {
	val settings by controller.settings.collectAsState()

	return VideoSpeedController.SpeedSteps.entries.map { step ->
		val speed = formatPlayerSpeed(step.speed)
		PlayerOption(
			label = if (step == VideoSpeedController.SpeedSteps.SPEED_1_00) {
				stringResource(R.string.player_speed_normal, speed)
			} else {
				speed
			},
			selected = step == settings.speed,
			onClick = { controller.selectSpeed(step) },
		)
	}
}

/**
 * Speed, quality and zoom, the settings the original controls have buttons for.
 */
@Composable
internal fun settingsGroups(controller: PlayerLookController): List<PlayerOptionGroup> {
	val settings by controller.settings.collectAsState()
	val context = LocalContext.current
	val qualities = remember(context) { getQualityProfiles(context) }

	return listOf(
		PlayerOptionGroup(stringResource(R.string.player_speed), speedOptions(controller)),
		PlayerOptionGroup(
			title = stringResource(R.string.player_quality),
			options = qualities.map { (key, label) ->
				PlayerOption(label, key == settings.quality) { controller.selectQuality(key) }
			},
		),
		PlayerOptionGroup(
			title = stringResource(R.string.lbl_zoom),
			options = ZoomMode.entries.map { mode ->
				PlayerOption(stringResource(mode.nameRes), mode == settings.zoom) { controller.selectZoom(mode) }
			},
		),
	)
}

/**
 * Option groups side by side over the whole screen, each a list under its title. Focus starts on the chosen option of
 * the first group. Back closes the panel (the controller handles it).
 */
@Composable
internal fun PlayerColumnsPanel(
	groups: List<PlayerOptionGroup>,
	theme: PlayerPanelTheme,
	modifier: Modifier = Modifier,
) {
	val shown = groups.filter { it.options.isNotEmpty() }
	val requesters = remember(shown.map { it.options.size }) {
		shown.map { group -> List(group.options.size) { FocusRequester() } }
	}

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(theme.scrim),
	) {
		Row(
			horizontalArrangement = Arrangement.spacedBy(theme.columnGap, Alignment.CenterHorizontally),
			modifier = Modifier
				.fillMaxSize()
				.padding(ColumnsPadding),
		) {
			shown.forEachIndexed { column, group ->
				Column(
					modifier = Modifier
						.width(theme.columnWidth)
						.fillMaxHeight(),
				) {
					Text(
						text = group.title,
						style = theme.title,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.padding(start = OptionPaddingHorizontal, bottom = TitleGap),
					)
					Column(
						modifier = Modifier
							.weight(1f, fill = false)
							.fillMaxWidth()
							.focusGroup()
							.verticalScroll(rememberScrollState()),
					) {
						group.options.forEachIndexed { index, option ->
							PlayerOptionRow(
								option = option,
								theme = theme,
								modifier = Modifier
									.focusProperties {
										if (index == 0) up = FocusRequester.Cancel
										if (index == group.options.lastIndex) down = FocusRequester.Cancel
										if (column == 0) left = FocusRequester.Cancel
										if (column == shown.lastIndex) right = FocusRequester.Cancel
									}
									.focusRequester(requesters[column][index]),
							)
						}
					}
				}
			}
		}
	}

	shown.firstOrNull()?.let { first ->
		InitialFocus(requesters[0][first.options.indexOfFirst { it.selected }.coerceAtLeast(0)])
	}
}

/**
 * Option groups one under the other in a panel at the right of the screen, over the controls. Focus starts on the
 * chosen option of the first group.
 */
@Composable
internal fun PlayerSidePanel(
	groups: List<PlayerOptionGroup>,
	theme: PlayerPanelTheme,
	modifier: Modifier = Modifier,
) {
	val shown = groups.filter { it.options.isNotEmpty() }
	val count = shown.sumOf { it.options.size }
	val requesters = remember(count) { List(count) { FocusRequester() } }

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(theme.scrim),
	) {
		Column(
			modifier = Modifier
				.align(Alignment.CenterEnd)
				.fillMaxHeight()
				.width(theme.panelWidth)
				.background(theme.panelBackground)
				.padding(SidePanelPadding)
				.focusGroup()
				.verticalScroll(rememberScrollState()),
		) {
			var number = 0
			shown.forEachIndexed { groupIndex, group ->
				if (groupIndex > 0) Spacer(Modifier.height(GroupGap))
				Text(
					text = group.title,
					style = theme.title,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.padding(start = OptionPaddingHorizontal, bottom = TitleGap / 2),
				)
				group.options.forEach { option ->
					val index = number++
					PlayerOptionRow(
						option = option,
						theme = theme,
						modifier = Modifier
							.focusProperties {
								if (index == 0) up = FocusRequester.Cancel
								if (index == count - 1) down = FocusRequester.Cancel
								left = FocusRequester.Cancel
								right = FocusRequester.Cancel
							}
							.focusRequester(requesters[index]),
					)
				}
			}
		}
	}

	shown.firstOrNull()?.let { first ->
		InitialFocus(requesters[first.options.indexOfFirst { it.selected }.coerceAtLeast(0)])
	}
}

@Composable
private fun PlayerOptionRow(
	option: PlayerOption,
	theme: PlayerPanelTheme,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) theme.focusBackground else theme.focusBackground.copy(alpha = 0f),
		animationSpec = tween(PANEL_FOCUS_MILLIS),
		label = "option",
	)
	val content by animateColorAsState(
		targetValue = when {
			focused -> theme.focusedText
			option.selected -> theme.selectedText
			else -> theme.text
		},
		animationSpec = tween(PANEL_FOCUS_MILLIS),
		label = "option text",
	)
	val scale by animateFloatAsState(
		targetValue = if (focused) theme.focusScale else 1f,
		animationSpec = tween(PANEL_FOCUS_MILLIS),
		label = "option scale",
	)

	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.fillMaxWidth()
			.heightIn(min = OptionHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(option.onClick)
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
				transformOrigin = TransformOrigin(0f, 0.5f)
			}
			.background(background, theme.focusShape)
			.padding(horizontal = OptionPaddingHorizontal, vertical = OptionPaddingVertical),
	) {
		Box(modifier = Modifier.size(CheckSize)) {
			if (option.selected) {
				PlayerIcon(
					icon = R.drawable.ic_check,
					color = if (focused) theme.focusedCheck else theme.check,
					size = CheckSize,
				)
			}
		}
		Text(
			text = option.label,
			style = theme.option,
			color = content,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(start = CheckGap),
		)
	}
}

/**
 * How a look draws the episodes of the season.
 */
@Immutable
internal data class PlayerEpisodesTheme(
	val scrim: Brush,
	val title: TextStyle,
	val label: TextStyle,
	val name: TextStyle,
	val text: Color,
	val focusedText: Color,
	val placeholder: Color,
	val shape: Shape,
	val focusBorder: Color,
	val focusBorderWidth: Dp,
	val focusScale: Float = 1f,
	val progress: Color,
	val progressTrack: Color,
	/**
	 * The background of a focused row in the list at the side of the screen.
	 */
	val focusBackground: Color = Color.Transparent,
	val panelBackground: Color = Color.Transparent,
	val panelWidth: Dp = 360.dp,
)

private val CardSize = DpSize(232.dp, 130.dp)
private val CardGap = 16.dp
private val CardTextGap = 8.dp
private val RowThumbnailSize = DpSize(112.dp, 63.dp)
private val ProgressHeight = 3.dp
private val EpisodesBottom = 56.dp

/**
 * The episodes of the season in a row at the bottom of the screen, focus on the one that plays.
 */
@Composable
internal fun PlayerEpisodesRow(
	controller: PlayerLookController,
	currentId: UUID?,
	theme: PlayerEpisodesTheme,
	modifier: Modifier = Modifier,
) {
	val episodes by controller.episodes.collectAsState()
	val items = episodes.orEmpty()
	val requesters = remember(items) { List(items.size) { FocusRequester() } }

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(theme.scrim),
	) {
		Column(
			modifier = Modifier
				.align(Alignment.BottomStart)
				.fillMaxWidth()
				.padding(bottom = EpisodesBottom),
		) {
			Text(
				text = stringResource(R.string.lbl_episodes),
				style = theme.title,
				modifier = Modifier.padding(start = 48.dp, bottom = TitleGap),
			)
			Row(
				horizontalArrangement = Arrangement.spacedBy(CardGap),
				modifier = Modifier
					.fillMaxWidth()
					.focusGroup()
					.horizontalScroll(rememberScrollState())
					.padding(horizontal = 48.dp),
			) {
				items.forEachIndexed { index, item ->
					PlayerEpisodeCard(
						item = item,
						playing = item.id == currentId,
						theme = theme,
						onClick = { controller.playEpisode(item.id) },
						modifier = Modifier
							.focusProperties {
								up = FocusRequester.Cancel
								down = FocusRequester.Cancel
								if (index == 0) left = FocusRequester.Cancel
								if (index == items.lastIndex) right = FocusRequester.Cancel
							}
							.focusRequester(requesters[index]),
					)
				}
			}
		}
	}

	if (items.isNotEmpty()) {
		InitialFocus(requesters[items.indexOfFirst { it.id == currentId }.coerceAtLeast(0)])
	}
}

@Composable
private fun PlayerEpisodeCard(
	item: LookItem,
	playing: Boolean,
	theme: PlayerEpisodesTheme,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val scale by animateFloatAsState(
		targetValue = if (focused) theme.focusScale else 1f,
		animationSpec = tween(PANEL_FOCUS_MILLIS),
		label = "episode scale",
	)

	Column(
		verticalArrangement = Arrangement.spacedBy(CardTextGap),
		modifier = modifier
			.width(CardSize.width)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick),
	) {
		Box(
			modifier = Modifier
				.size(CardSize)
				.graphicsLayer {
					scaleX = scale
					scaleY = scale
				}
				.clip(theme.shape)
				.background(theme.placeholder),
		) {
			LookImage(
				image = item.images.landscape ?: item.images.primary,
				size = CardSize,
				modifier = Modifier.fillMaxSize(),
			)
			EpisodeProgress(item, playing, theme, Modifier.align(Alignment.BottomStart))
			if (focused) {
				Box(
					modifier = Modifier
						.fillMaxSize()
						.border(theme.focusBorderWidth, theme.focusBorder, theme.shape),
				)
			}
		}
		Text(
			text = episodeMeta(item),
			style = theme.label,
			color = if (focused) theme.focusedText else theme.text,
			maxLines = 1,
		)
		Text(
			text = item.name,
			style = theme.name,
			color = if (focused) theme.focusedText else theme.text,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
		)
	}
}

/**
 * The episodes of the season in a list in a panel at the right of the screen, focus on the one that plays.
 */
@Composable
internal fun PlayerEpisodesList(
	controller: PlayerLookController,
	currentId: UUID?,
	theme: PlayerEpisodesTheme,
	modifier: Modifier = Modifier,
) {
	val episodes by controller.episodes.collectAsState()
	val items = episodes.orEmpty()
	val requesters = remember(items) { List(items.size) { FocusRequester() } }

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(theme.scrim),
	) {
		Column(
			modifier = Modifier
				.align(Alignment.CenterEnd)
				.fillMaxHeight()
				.width(theme.panelWidth)
				.background(theme.panelBackground)
				.padding(SidePanelPadding),
		) {
			Text(
				text = stringResource(R.string.lbl_episodes),
				style = theme.title,
				modifier = Modifier.padding(start = OptionPaddingHorizontal, bottom = TitleGap),
			)
			Column(
				modifier = Modifier
					.fillMaxWidth()
					.focusGroup()
					.verticalScroll(rememberScrollState()),
			) {
				items.forEachIndexed { index, item ->
					PlayerEpisodeRow(
						item = item,
						playing = item.id == currentId,
						theme = theme,
						onClick = { controller.playEpisode(item.id) },
						modifier = Modifier
							.focusProperties {
								left = FocusRequester.Cancel
								right = FocusRequester.Cancel
								if (index == 0) up = FocusRequester.Cancel
								if (index == items.lastIndex) down = FocusRequester.Cancel
							}
							.focusRequester(requesters[index]),
					)
				}
			}
		}
	}

	if (items.isNotEmpty()) {
		InitialFocus(requesters[items.indexOfFirst { it.id == currentId }.coerceAtLeast(0)])
	}
}

@Composable
private fun PlayerEpisodeRow(
	item: LookItem,
	playing: Boolean,
	theme: PlayerEpisodesTheme,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) theme.focusBackground else theme.focusBackground.copy(alpha = 0f),
		animationSpec = tween(PANEL_FOCUS_MILLIS),
		label = "episode",
	)
	val content = if (focused) theme.focusedText else theme.text

	Row(
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(CheckGap),
		modifier = modifier
			.fillMaxWidth()
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, theme.shape)
			.padding(OptionPaddingVertical),
	) {
		Box(
			modifier = Modifier
				.size(RowThumbnailSize)
				.clip(theme.shape)
				.background(theme.placeholder),
		) {
			LookImage(
				image = item.images.landscape ?: item.images.primary,
				size = RowThumbnailSize,
				modifier = Modifier.fillMaxSize(),
			)
			EpisodeProgress(item, playing, theme, Modifier.align(Alignment.BottomStart))
		}
		Column(modifier = Modifier.weight(1f)) {
			Text(text = episodeMeta(item), style = theme.label, color = content, maxLines = 1)
			Text(
				text = item.name,
				style = theme.name,
				color = content,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
			)
		}
	}
}

/**
 * The progress of an episode at the bottom of its picture: full for the one that plays, the watched part for the others.
 */
@Composable
private fun EpisodeProgress(
	item: LookItem,
	playing: Boolean,
	theme: PlayerEpisodesTheme,
	modifier: Modifier = Modifier,
) {
	val progress = if (playing) 1f else item.progress ?: return

	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(ProgressHeight)
			.drawBehind {
				drawRect(theme.progressTrack)
				drawRect(theme.progress, size = size.copy(width = size.width * progress), topLeft = Offset.Zero)
			},
	)
}

/**
 * "E3 · 42m" for an episode card.
 */
@Composable
private fun episodeMeta(item: LookItem): String = listOfNotNull(
	item.episodeNumber?.let { stringResource(R.string.lbl_episode_number, it) },
	item.runtimeText(),
).joinToString(LOOK_META_SEPARATOR)
