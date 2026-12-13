package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.LookAvatar
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.settings.SettingItem
import org.jellyfin.androidtv.ui.settings.interactive
import org.jellyfin.androidtv.ui.settings.isClear
import org.jellyfin.androidtv.ui.settings.keyName
import org.jellyfin.androidtv.ui.settings.swatchColor
import org.jellyfin.androidtv.ui.settings.text

/**
 * The colours of the Lumina settings, on top of [LuminaColors].
 */
internal object LuminaSettingsColors {
	/**
	 * The see-through dark blue of the rows and panels, which lets the background picture show through.
	 */
	val Panel = Color(0x99142042)

	/**
	 * A focused row: a lighter, solid blue, which covers the lines between the items.
	 */
	val PanelFocused = Color(0xFF26386B)

	/**
	 * The panel of a choice, a slider or a question, over the dimmed page.
	 */
	val Dialog = Color(0xF2121A35)
	val DialogBorder = Color(0x33FFFFFF)

	/**
	 * Dims the page behind a panel.
	 */
	val Scrim = Color(0xB3050814)
	val Divider = Color(0x1FFFFFFF)

	/**
	 * A switch that is on, a check mark and the filled part of a slider.
	 */
	val Accent = Color(0xFF2E7CF6)
	val SwitchOff = Color(0x4DFFFFFF)
}

internal object LuminaSettingsShapes {
	val Row = RoundedCornerShape(12.dp)
	val Panel = RoundedCornerShape(14.dp)
	val Dialog = RoundedCornerShape(18.dp)
	val Preview = RoundedCornerShape(12.dp)
}

/**
 * The text styles of the Lumina settings, in Nunito Sans like the rest of the look.
 */
internal object LuminaSettingsText {
	private val Font = LookFonts.NunitoSans

	val Title = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = LuminaColors.TextPrimary)
	val Category = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = LuminaColors.TextPrimary)
	val Item = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = LuminaColors.TextPrimary)
	val Value = TextStyle(fontFamily = Font, fontSize = 13.sp, color = LuminaColors.TextSecondary)
	val Name = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = LuminaColors.TextPrimary)

	/**
	 * The value of a slider, the button of a key capture and the question of a confirmation.
	 */
	val Large = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 24.sp,
		lineHeight = 30.sp,
		color = LuminaColors.TextPrimary,
	)

	/**
	 * The text of a button on a panel. It takes the colour of the button.
	 */
	val Button = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}

/**
 * How much a focused row grows: a little, the tiles of the home grow more.
 */
private const val ROW_FOCUSED_SCALE = 1.03f

/**
 * How long a switch takes to move.
 */
private const val SWITCH_MILLIS = 150

/**
 * Items that can't be changed right now are dimmed.
 */
private const val DISABLED_ALPHA = 0.4f

private val RowHeight = 52.dp
private val RowPaddingVertical = 8.dp
private val FocusBorder = 2.dp
private val FocusGlow = 12.dp
private val ValueGap = 16.dp
private val ValueMaxWidth = 220.dp
private val TrailingGap = 12.dp
private val ChevronSize = 18.dp

private val SwitchWidth = 40.dp
private val SwitchHeight = 22.dp
private val SwitchPadding = 3.dp
private val SwitchKnob = 16.dp

private val AvatarSize = 56.dp
private val ProfileGap = 16.dp
private val ProfilePadding = 14.dp

/**
 * A row that takes focus: a rounded [container] that grows a little with a white border and a soft glow while
 * focused, like the tiles of the home, and draws over its neighbours meanwhile.
 */
@Composable
internal fun LuminaSettingsRow(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	container: Color = Color.Transparent,
	content: @Composable RowScope.() -> Unit,
) {
	var focused by remember { mutableStateOf(false) }

	Surface(
		onClick = onClick,
		modifier = modifier
			.zIndex(if (focused) 1f else 0f)
			.onFocusChanged { focused = it.isFocused }
			.fillMaxWidth(),
		shape = ClickableSurfaceDefaults.shape(shape = LuminaSettingsShapes.Row),
		colors = ClickableSurfaceDefaults.colors(
			containerColor = container,
			contentColor = LuminaColors.TextPrimary,
			focusedContainerColor = LuminaSettingsColors.PanelFocused,
			focusedContentColor = LuminaColors.TextPrimary,
			pressedContainerColor = LuminaSettingsColors.PanelFocused,
			pressedContentColor = LuminaColors.TextPrimary,
		),
		scale = ClickableSurfaceDefaults.scale(focusedScale = ROW_FOCUSED_SCALE),
		border = ClickableSurfaceDefaults.border(
			focusedBorder = Border(
				border = BorderStroke(FocusBorder, LuminaColors.TextPrimary),
				shape = LuminaSettingsShapes.Row,
			),
		),
		glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(elevationColor = LuminaColors.TileShadow, elevation = FocusGlow)),
	) {
		LuminaRowLayout(content = content)
	}
}

/**
 * The inside of a row: its content in a line, at least [RowHeight] high.
 */
@Composable
private fun LuminaRowLayout(
	modifier: Modifier = Modifier,
	content: @Composable RowScope.() -> Unit,
) {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.fillMaxWidth()
			.heightIn(min = RowHeight)
			.padding(horizontal = LuminaSettingsDimens.TextStart, vertical = RowPaddingVertical),
		content = content,
	)
}

/**
 * The arrow at the end of a row that opens something.
 */
@Composable
internal fun LuminaChevron(modifier: Modifier = Modifier) {
	Icon(
		painter = painterResource(R.drawable.lumina_ic_chevron),
		contentDescription = null,
		tint = LuminaColors.TextSecondary,
		modifier = modifier
			.padding(start = TrailingGap)
			.size(ChevronSize),
	)
}

/**
 * One item of a page, on the panel of its section.
 */
@Composable
internal fun LuminaSettingsItem(
	item: SettingItem,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	when (item) {
		is SettingItem.Profile -> LuminaSettingsProfile(item, modifier)
		is SettingItem.SubtitlePreview -> LuminaSubtitlePreview(item, modifier.fillMaxWidth())
		// An item that can't be changed any more loses focus without hearing about it
		else -> if (item.interactive) {
			LuminaSettingsRow(onClick = onClick, modifier = modifier) { LuminaItemContent(item) }
		} else {
			LuminaRowLayout(modifier = modifier.alpha(if (item.enabled) 1f else DISABLED_ALPHA)) { LuminaItemContent(item) }
		}
	}
}

/**
 * The name of an item with more about it under it, what it is set to at the end, then a switch for a toggle, or
 * an arrow for an item that opens something.
 */
@Composable
private fun RowScope.LuminaItemContent(item: SettingItem) {
	Column(modifier = Modifier.weight(1f)) {
		Text(text = item.title.text(), style = LuminaSettingsText.Item, maxLines = 2, overflow = TextOverflow.Ellipsis)
		item.summaryText()?.let { Text(text = it, style = LuminaText.Meta, maxLines = 3, overflow = TextOverflow.Ellipsis) }
	}

	item.valueText()?.let { value ->
		Text(
			text = value,
			style = LuminaSettingsText.Value,
			textAlign = TextAlign.End,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier
				.padding(start = ValueGap)
				.widthIn(max = ValueMaxWidth),
		)
	}

	when (item) {
		is SettingItem.Toggle -> LuminaSwitch(checked = item.checked, modifier = Modifier.padding(start = TrailingGap))
		is SettingItem.Choice, is SettingItem.Slider, is SettingItem.KeyCapture, is SettingItem.Link -> LuminaChevron()
		else -> Unit
	}
}

/**
 * What an item is set to, at the end of its row.
 */
@Composable
private fun SettingItem.valueText(): String? = when (this) {
	is SettingItem.Choice -> value.text()
	is SettingItem.Slider -> value.text()
	is SettingItem.KeyCapture -> keyName(LocalContext.current, keyCode)
	is SettingItem.Info -> value.text()
	else -> null
}

/**
 * More about an item, under its name.
 */
@Composable
private fun SettingItem.summaryText(): String? = when (this) {
	is SettingItem.Toggle -> summary?.text()
	is SettingItem.Choice -> summary?.text()
	is SettingItem.Slider -> summary?.text()
	is SettingItem.Action -> summary?.text()
	is SettingItem.Link -> summary?.text()
	else -> null
}

/**
 * The switch of a toggle: a blue pill with the knob at the right when on, a grey one with the knob at the left
 * when off.
 */
@Composable
private fun LuminaSwitch(checked: Boolean, modifier: Modifier = Modifier) {
	val track by animateColorAsState(
		targetValue = if (checked) LuminaSettingsColors.Accent else LuminaSettingsColors.SwitchOff,
		animationSpec = tween(SWITCH_MILLIS),
		label = "switch",
	)
	val knob by animateFloatAsState(
		targetValue = if (checked) 1f else -1f,
		animationSpec = tween(SWITCH_MILLIS),
		label = "switch knob",
	)

	Box(
		modifier = modifier
			.size(SwitchWidth, SwitchHeight)
			.background(track, CircleShape)
			.padding(SwitchPadding),
	) {
		Box(
			modifier = Modifier
				.align(BiasAlignment(horizontalBias = knob, verticalBias = 0f))
				.size(SwitchKnob)
				.background(LuminaColors.TextPrimary, CircleShape),
		)
	}
}

/**
 * The signed-in user: the round avatar like on the rail of the home, the name and the server.
 */
@Composable
private fun LuminaSettingsProfile(item: SettingItem.Profile, modifier: Modifier) {
	Row(
		horizontalArrangement = Arrangement.spacedBy(ProfileGap),
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = LuminaSettingsDimens.TextStart, vertical = ProfilePadding),
	) {
		LookAvatar(
			user = item.user,
			size = AvatarSize,
			modifier = Modifier
				.size(AvatarSize)
				.clip(CircleShape)
				.background(LuminaColors.Surface),
		)

		Column {
			Text(
				text = item.user?.name ?: item.title.text(),
				style = LuminaSettingsText.Name,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
			item.server?.let { server ->
				Text(text = server.text(), style = LuminaText.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
			}
		}
	}
}

/**
 * Text size of the sample subtitle at 100 %: about what the player shows on this smaller picture.
 */
private const val PREVIEW_TEXT_SP = 18f
private val PreviewMinHeight = 104.dp
private val PreviewPadding = 12.dp
private val PreviewOutline = 2.dp
private val PreviewTextPaddingHorizontal = 6.dp
private val PreviewTextPaddingVertical = 2.dp

/**
 * A dark blue picture behind the sample, like a video.
 */
private val PreviewBackground = Brush.verticalGradient(listOf(LuminaColors.Surface, LuminaColors.Background))

/**
 * A sample subtitle with the chosen size, weight and colours, on a dark picture with rounded corners.
 */
@Composable
internal fun LuminaSubtitlePreview(item: SettingItem.SubtitlePreview, modifier: Modifier = Modifier) {
	val style = item.style
	val text = item.title.text()
	// The outline is drawn under the text, so only its outer half shows
	val outline = with(LocalDensity.current) { PreviewOutline.toPx() * 2 }
	val base = TextStyle(
		fontSize = (PREVIEW_TEXT_SP * style.size).sp,
		fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
		textAlign = TextAlign.Center,
	)

	Box(
		contentAlignment = Alignment.BottomCenter,
		modifier = modifier
			.heightIn(min = PreviewMinHeight)
			.clip(LuminaSettingsShapes.Preview)
			.background(PreviewBackground)
			.border(1.dp, LuminaSettingsColors.DialogBorder, LuminaSettingsShapes.Preview)
			.padding(PreviewPadding),
	) {
		Box(
			modifier = Modifier
				.background(swatchColor(style.backgroundColor))
				.padding(horizontal = PreviewTextPaddingHorizontal, vertical = PreviewTextPaddingVertical),
		) {
			if (!isClear(style.strokeColor)) {
				Text(
					text = text,
					style = base.copy(
						color = swatchColor(style.strokeColor),
						drawStyle = Stroke(width = outline, join = StrokeJoin.Round),
					),
				)
			}
			Text(text = text, style = base.copy(color = swatchColor(style.textColor)))
		}
	}
}
