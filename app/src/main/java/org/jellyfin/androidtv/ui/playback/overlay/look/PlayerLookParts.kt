package org.jellyfin.androidtv.ui.playback.overlay.look

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable

/**
 * How a look draws its seek bar.
 */
@Immutable
internal data class PlayerSeekBarStyle(
	val trackHeight: Dp,
	val focusedTrackHeight: Dp,
	val played: Color,
	val buffered: Color,
	val track: Color,
	val knob: Color,
	val knobSize: Dp,
	/**
	 * Whether the knob shows without focus too. Without, it only shows on the focused bar.
	 */
	val knobAlwaysShown: Boolean,
	/**
	 * A soft light around the knob, or null for none.
	 */
	val knobGlow: Color? = null,
	/**
	 * Round ends, or square ones.
	 */
	val rounded: Boolean = true,
	/**
	 * The picture of the moment the bar is moved to.
	 */
	val thumbnailWidth: Dp = 160.dp,
	val thumbnailShape: Shape,
	val thumbnailBorder: Color,
	val thumbnailText: TextStyle,
)

/**
 * The height of the focusable area of a seek bar, around its thin track.
 */
private val SeekBarHeight = 24.dp
private val ThumbnailGap = 10.dp
private val ThumbnailTextGap = 6.dp
private const val SEEK_BAR_FOCUS_MILLIS = 150
private const val THUMBNAIL_RATIO = 16f / 9f
private const val GLOW_STEPS = 3
private const val GLOW_ALPHA = 0.18f
private const val GLOW_GROWTH = 0.45f

/**
 * The seek bar of the controls: Left and Right move it back and forward by the skip lengths of the settings and
 * show the trickplay picture of that moment above it, OK seeks there at once (or plays and pauses when it wasn't
 * moved). Give it its place and its Up and Down neighbours with [modifier].
 */
@Composable
internal fun PlayerSeekBar(
	media: PlayerMedia,
	scrubMs: Long?,
	thumbnail: PlayerThumbnail?,
	style: PlayerSeekBarStyle,
	withHours: Boolean,
	onScrub: (forward: Boolean) -> Unit,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val trackHeight by animateDpAsState(
		targetValue = if (focused) style.focusedTrackHeight else style.trackHeight,
		animationSpec = tween(SEEK_BAR_FOCUS_MILLIS),
		label = "seek bar",
	)
	val position = scrubMs ?: media.positionMs
	val played = fraction(position, media.durationMs)
	val buffered = fraction(media.bufferedMs, media.durationMs).coerceAtLeast(played)
	val showKnob = focused || style.knobAlwaysShown

	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(SeekBarHeight)
			.onFocusChanged { focused = it.isFocused }
			.onPreviewKeyEvent { event ->
				when (event.key) {
					Key.DirectionLeft, Key.DirectionRight -> {
						if (event.type == KeyEventType.KeyDown) onScrub(event.key == Key.DirectionRight)
						true
					}

					else -> false
				}
			}
			.emberClickable(onClick)
			.drawBehind {
				drawSeekBar(
					style = style,
					trackHeight = trackHeight.toPx(),
					played = played,
					buffered = buffered,
					showKnob = showKnob,
				)
			},
	) {
		if (scrubMs != null) {
			PlayerThumbnailPreview(
				positionMs = scrubMs,
				thumbnail = thumbnail,
				style = style,
				withHours = withHours,
				modifier = Modifier.aboveSeekBar(played),
			)
		}
	}
}

private fun fraction(value: Long, total: Long): Float =
	if (total > 0) (value.toFloat() / total).coerceIn(0f, 1f) else 0f

private fun DrawScope.drawSeekBar(
	style: PlayerSeekBarStyle,
	trackHeight: Float,
	played: Float,
	buffered: Float,
	showKnob: Boolean,
) {
	val top = (size.height - trackHeight) / 2
	val corner = if (style.rounded) CornerRadius(trackHeight / 2) else CornerRadius.Zero

	fun bar(color: Color, end: Float) {
		if (end <= 0f) return
		drawRoundRect(
			color = color,
			topLeft = Offset(0f, top),
			size = Size(size.width * end, trackHeight),
			cornerRadius = corner,
		)
	}

	bar(style.track, 1f)
	bar(style.buffered, buffered)
	bar(style.played, played)

	if (showKnob) {
		val center = Offset(size.width * played, size.height / 2)
		val radius = style.knobSize.toPx() / 2
		style.knobGlow?.let { glow ->
			for (step in GLOW_STEPS downTo 1) {
				drawCircle(color = glow, radius = radius * (1 + GLOW_GROWTH * step), center = center, alpha = GLOW_ALPHA)
			}
		}
		drawCircle(color = style.knob, radius = radius, center = center)
	}
}

/**
 * Places the thumbnail above the seek bar, centred over the knob at [played] of the bar, without going past the
 * ends of the bar. It takes no room of its own.
 */
private fun Modifier.aboveSeekBar(played: Float): Modifier = layout { measurable, constraints ->
	val barWidth = constraints.maxWidth
	val placeable = measurable.measure(Constraints())
	val gap = ThumbnailGap.roundToPx()
	layout(0, 0) {
		val x = (barWidth * played - placeable.width / 2f).toInt()
			.coerceAtMost(barWidth - placeable.width)
			.coerceAtLeast(0)
		placeable.place(x, -placeable.height - gap)
	}
}

@Composable
private fun PlayerThumbnailPreview(
	positionMs: Long,
	thumbnail: PlayerThumbnail?,
	style: PlayerSeekBarStyle,
	withHours: Boolean,
	modifier: Modifier = Modifier,
) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(ThumbnailTextGap),
		modifier = modifier.width(style.thumbnailWidth),
	) {
		if (thumbnail != null) {
			Image(
				bitmap = thumbnail.image,
				contentDescription = null,
				contentScale = ContentScale.Crop,
				modifier = Modifier
					.fillMaxWidth()
					.aspectRatio(THUMBNAIL_RATIO)
					.clip(style.thumbnailShape)
					.border(1.dp, style.thumbnailBorder, style.thumbnailShape),
			)
		}
		Text(text = formatPlayerTime(positionMs, withHours), style = style.thumbnailText)
	}
}

/**
 * A drawable in one colour.
 */
@Composable
internal fun PlayerIcon(
	@DrawableRes icon: Int,
	color: Color,
	size: Dp,
	modifier: Modifier = Modifier,
	contentDescription: String? = null,
) {
	Image(
		painter = painterResource(icon),
		contentDescription = contentDescription,
		colorFilter = ColorFilter.tint(color),
		modifier = modifier.size(size),
	)
}

/**
 * The round arrow of skipping back or forward, with the seconds it skips in it (from the skip length settings).
 */
@Composable
internal fun PlayerSkipIcon(
	forward: Boolean,
	seconds: Long,
	color: Color,
	size: Dp,
	textStyle: TextStyle,
) {
	Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
		PlayerIcon(
			icon = if (forward) R.drawable.player_ic_forward else R.drawable.player_ic_replay,
			color = color,
			size = size,
			contentDescription = stringResource(if (forward) R.string.fast_forward else R.string.rewind),
		)
		Text(text = seconds.toString(), style = textStyle, color = color)
	}
}

/**
 * The season and episode label of what plays, like "S1:E3" with [separator] ":".
 */
@Composable
internal fun PlayerMedia.episodeLabel(separator: String): String? = playerEpisodeLabel(
	seasonNumber = seasonNumber,
	episodeNumber = episodeNumber,
	separator = separator,
	season = { stringResource(R.string.lbl_season_number, it) },
	episode = { stringResource(R.string.lbl_episode_number, it) },
)
