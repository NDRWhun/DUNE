package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.LookAvatar
import org.jellyfin.androidtv.ui.settings.SettingItem
import org.jellyfin.androidtv.ui.settings.interactive
import org.jellyfin.androidtv.ui.settings.isClear
import org.jellyfin.androidtv.ui.settings.keyName
import org.jellyfin.androidtv.ui.settings.swatchColor
import org.jellyfin.androidtv.ui.settings.text

/**
 * The colours of text on a focused (white) item.
 */
private val FocusedValue = Color(0xFF333333)
private val FocusedSummary = Color(0xFF555555)

/**
 * The outline of an unchecked box on a focused item.
 */
private val FocusedOutline = Color(0xFF4C4C4C)

/**
 * Items that can't be changed right now are dimmed.
 */
private const val DISABLED_ALPHA = 0.38f

private val CheckboxSize = 18.dp
private val CheckSize = 14.dp
private val CheckboxStroke = 2.dp
private val CheckboxShape = RoundedCornerShape(2.dp)
private val CheckboxGap = 16.dp

/**
 * One item of a page: a white pill with black text while it has focus. A toggle has a check box at its end.
 */
@Composable
internal fun EmberSettingsItem(
	item: SettingItem,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	when (item) {
		is SettingItem.Profile -> EmberSettingsProfile(item, modifier)
		is SettingItem.SubtitlePreview -> EmberSubtitlePreview(item, modifier)
		else -> EmberSettingsRow(item, onClick, modifier)
	}
}

/**
 * The colours of an item, fading in [EMBER_FOCUS_MILLIS] when focus comes or goes.
 */
@Immutable
private data class EmberItemColors(
	val background: Color,
	val label: Color,
	val value: Color,
	val summary: Color,
)

@Composable
private fun emberItemColors(focused: Boolean): EmberItemColors {
	val background by animateColorAsState(
		targetValue = if (focused) EmberColors.TextPrimary else Color.Transparent,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "item",
	)
	val label by animateColorAsState(
		targetValue = if (focused) EmberColors.Background else EmberColors.TextPrimary,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "item label",
	)
	val value by animateColorAsState(
		targetValue = if (focused) FocusedValue else EmberColors.Synopsis,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "item value",
	)
	val summary by animateColorAsState(
		targetValue = if (focused) FocusedSummary else EmberColors.Meta,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "item summary",
	)
	return EmberItemColors(background, label, value, summary)
}

/**
 * An item with its name, and what it is set to under it.
 */
@Composable
private fun EmberSettingsRow(
	item: SettingItem,
	onClick: () -> Unit,
	modifier: Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	// An item that can't be changed any more loses focus without hearing about it
	val shownFocused = focused && item.interactive
	val colors = emberItemColors(shownFocused)
	val focusable = if (item.interactive) {
		Modifier
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
	} else {
		Modifier
	}

	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.fillMaxWidth()
			.then(focusable)
			.alpha(if (item.enabled) 1f else DISABLED_ALPHA)
			.background(colors.background, EmberSettingsDimens.ItemShape)
			.padding(horizontal = EmberSettingsDimens.ItemPadding, vertical = EmberSettingsDimens.ItemPaddingVertical),
	) {
		Column(modifier = Modifier.weight(1f)) {
			Text(text = item.title.text(), style = EmberText.Menu, color = colors.label)
			item.valueText()?.let { Text(text = it, style = EmberText.Synopsis, color = colors.value) }
			item.summaryText()?.let { Text(text = it, style = EmberText.Meta, color = colors.summary) }
		}

		if (item is SettingItem.Toggle) {
			EmberCheckbox(
				checked = item.checked,
				inverted = shownFocused,
				modifier = Modifier.padding(start = CheckboxGap),
			)
		}
	}
}

/**
 * What an item is set to, or what it does.
 */
@Composable
private fun SettingItem.valueText(): String? = when (this) {
	is SettingItem.Toggle -> summary?.text()
	is SettingItem.Choice -> value.text()
	is SettingItem.Slider -> value.text()
	is SettingItem.KeyCapture -> keyName(LocalContext.current, keyCode)
	is SettingItem.Action -> summary?.text()
	is SettingItem.Link -> summary?.text()
	is SettingItem.Info -> value.text()
	is SettingItem.SubtitlePreview, is SettingItem.Profile -> null
}

/**
 * More about a choice or a slider, under its value.
 */
@Composable
private fun SettingItem.summaryText(): String? = when (this) {
	is SettingItem.Choice -> summary?.text()
	is SettingItem.Slider -> summary?.text()
	else -> null
}

/**
 * The check box of a toggle: a grey outline when off, a white box with a black check when on. On a focused (white)
 * item the colours swap.
 */
@Composable
private fun EmberCheckbox(
	checked: Boolean,
	inverted: Boolean,
	modifier: Modifier = Modifier,
) {
	val box = if (checked) {
		Modifier.background(if (inverted) EmberColors.Background else EmberColors.TextPrimary, CheckboxShape)
	} else {
		Modifier.border(CheckboxStroke, if (inverted) FocusedOutline else EmberColors.TextSecondary, CheckboxShape)
	}

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.size(CheckboxSize)
			.then(box),
	) {
		if (checked) {
			Image(
				painter = painterResource(R.drawable.ic_check),
				contentDescription = null,
				colorFilter = ColorFilter.tint(if (inverted) EmberColors.TextPrimary else EmberColors.Background),
				modifier = Modifier.size(CheckSize),
			)
		}
	}
}

/**
 * The signed-in user: the avatar on a red square like on the profile row of the home screen, the name and the
 * server.
 */
@Composable
private fun EmberSettingsProfile(item: SettingItem.Profile, modifier: Modifier) {
	Row(
		horizontalArrangement = Arrangement.spacedBy(EmberDimens.ProfileGap),
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier.padding(
			horizontal = EmberSettingsDimens.ItemPadding,
			vertical = EmberSettingsDimens.ItemPaddingVertical,
		),
	) {
		LookAvatar(
			user = item.user,
			size = EmberDimens.ProfileAvatarSize,
			modifier = Modifier
				.size(EmberDimens.ProfileAvatarSize)
				.clip(RoundedCornerShape(EmberDimens.ProfileAvatarRadius))
				.background(EmberColors.Accent),
		)

		Column {
			Text(
				text = item.user?.name ?: item.title.text(),
				style = EmberText.ProfileName,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
			item.server?.let { server ->
				Text(text = server.text(), style = EmberText.Synopsis, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private val PreviewShape = RoundedCornerShape(4.dp)
private val PreviewOutline = 2.dp
private val PreviewTextPaddingHorizontal = 6.dp
private val PreviewTextPaddingVertical = 2.dp

/**
 * A dark picture behind the sample, like a video.
 */
private val PreviewBackground = Brush.verticalGradient(listOf(EmberColors.Placeholder, EmberColors.Background))

/**
 * A sample subtitle with the chosen size, weight and colours, on a dark picture.
 */
@Composable
internal fun EmberSubtitlePreview(item: SettingItem.SubtitlePreview, modifier: Modifier = Modifier) {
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
			.fillMaxWidth()
			.heightIn(min = PreviewMinHeight)
			.clip(PreviewShape)
			.background(PreviewBackground)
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
