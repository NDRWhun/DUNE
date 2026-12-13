package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable
import org.jellyfin.androidtv.ui.home.looks.shared.LookAvatar
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.settings.SettingItem
import org.jellyfin.androidtv.ui.settings.interactive
import org.jellyfin.androidtv.ui.settings.isClear
import org.jellyfin.androidtv.ui.settings.keyName
import org.jellyfin.androidtv.ui.settings.swatchColor
import org.jellyfin.androidtv.ui.settings.text

private val SwitchWidth = 36.dp
private val SwitchHeight = 20.dp
private val SwitchThumb = 14.dp
private val SwitchInset = 3.dp
private val SwitchGap = 16.dp

private val ProfileAvatar = 56.dp
private val ProfileGap = 16.dp
private val ProfileName = TextStyle(
	fontFamily = LookFonts.Inter,
	fontWeight = FontWeight.Bold,
	fontSize = 22.sp,
	color = NocturneColors.TextPrimary,
)

/**
 * One item of a page: a dark card, solid white with dark text while it has focus. A toggle has a purple switch at
 * its end.
 */
@Composable
internal fun NocturneSettingsItem(
	item: SettingItem,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	when (item) {
		is SettingItem.Profile -> NocturneSettingsProfile(item, modifier)
		is SettingItem.SubtitlePreview -> NocturneSubtitlePreview(item, modifier)
		else -> NocturneSettingsCard(item, onClick, modifier)
	}
}

/**
 * The colours of a card, fading in [NOCTURNE_SETTINGS_FOCUS_MILLIS] when focus comes or goes.
 */
@Immutable
private data class NocturneCardColors(
	val background: Color,
	val label: Color,
	val value: Color,
	val summary: Color,
)

@Composable
private fun nocturneCardColors(focused: Boolean): NocturneCardColors {
	val background by animateColorAsState(
		targetValue = if (focused) NocturneSettingsColors.Focus else NocturneSettingsColors.Card,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "card",
	)
	val label by animateColorAsState(
		targetValue = if (focused) NocturneSettingsColors.OnFocus else NocturneColors.TextPrimary,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "card label",
	)
	val value by animateColorAsState(
		targetValue = if (focused) NocturneSettingsColors.OnFocusValue else NocturneColors.Synopsis,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "card value",
	)
	val summary by animateColorAsState(
		targetValue = if (focused) NocturneSettingsColors.OnFocusSummary else NocturneColors.TextSecondary,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "card summary",
	)
	return NocturneCardColors(background, label, value, summary)
}

/**
 * An item as a card, with its name, and what it is set to under it.
 */
@Composable
private fun NocturneSettingsCard(
	item: SettingItem,
	onClick: () -> Unit,
	modifier: Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	// An item that can't be changed any more loses focus without hearing about it
	val shownFocused = focused && item.interactive
	val colors = nocturneCardColors(shownFocused)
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
			.heightIn(min = NocturneSettingsDimens.ItemMinHeight)
			.then(focusable)
			.alpha(if (item.enabled) 1f else NOCTURNE_SETTINGS_DISABLED_ALPHA)
			.background(colors.background, NocturneSettingsDimens.ItemShape)
			.padding(
				horizontal = NocturneSettingsDimens.ItemPadding,
				vertical = NocturneSettingsDimens.ItemPaddingVertical,
			),
	) {
		Column(modifier = Modifier.weight(1f)) {
			Text(text = item.title.text(), style = NocturneSettingsText.Item, color = colors.label)
			item.valueText()?.let { Text(text = it, style = NocturneSettingsText.Value, color = colors.value) }
			item.summaryText()?.let { Text(text = it, style = NocturneSettingsText.Summary, color = colors.summary) }
		}

		if (item is SettingItem.Toggle) {
			NocturneSwitch(
				checked = item.checked,
				onFocus = shownFocused,
				modifier = Modifier.padding(start = SwitchGap),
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
 * The switch of a toggle: a purple pill with the white knob at its end when on, a grey one with the knob at its
 * start when off. The grey is lighter on a focused (white) card.
 */
@Composable
private fun NocturneSwitch(
	checked: Boolean,
	onFocus: Boolean,
	modifier: Modifier = Modifier,
) {
	val track by animateColorAsState(
		targetValue = when {
			checked -> NocturneColors.Accent
			onFocus -> NocturneSettingsColors.SwitchOffFocused
			else -> NocturneSettingsColors.SwitchOff
		},
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "switch",
	)
	val knob by animateDpAsState(
		targetValue = if (checked) SwitchWidth - SwitchThumb - SwitchInset else SwitchInset,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "switch knob",
	)

	Box(
		contentAlignment = Alignment.CenterStart,
		modifier = modifier
			.size(SwitchWidth, SwitchHeight)
			.background(track, CircleShape),
	) {
		Box(
			modifier = Modifier
				.offset(x = knob)
				.size(SwitchThumb)
				.background(Color.White, CircleShape),
		)
	}
}

/**
 * The signed-in user: the round avatar on deep purple like in the menu, the name and the server.
 */
@Composable
private fun NocturneSettingsProfile(item: SettingItem.Profile, modifier: Modifier) {
	Row(
		horizontalArrangement = Arrangement.spacedBy(ProfileGap),
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier.padding(
			horizontal = NocturneSettingsDimens.ItemPadding,
			vertical = NocturneSettingsDimens.ItemPaddingVertical,
		),
	) {
		LookAvatar(
			user = item.user,
			size = ProfileAvatar,
			modifier = Modifier
				.size(ProfileAvatar)
				.clip(CircleShape)
				.background(NocturneColors.AccentDeep),
		)

		Column {
			Text(
				text = item.user?.name ?: item.title.text(),
				style = ProfileName,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
			item.server?.let { server ->
				Text(
					text = server.text(),
					style = NocturneSettingsText.Value,
					color = NocturneColors.Synopsis,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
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
private val PreviewShape = RoundedCornerShape(8.dp)
private val PreviewOutline = 2.dp
private val PreviewTextPaddingHorizontal = 6.dp
private val PreviewTextPaddingVertical = 2.dp

/**
 * A dark purple picture behind the sample, like a video.
 */
private val PreviewBackground = Brush.verticalGradient(listOf(NocturneColors.AccentDeep, NocturneColors.Surface))

/**
 * A sample subtitle with the chosen size, weight and colours, on a dark picture.
 */
@Composable
internal fun NocturneSubtitlePreview(item: SettingItem.SubtitlePreview, modifier: Modifier = Modifier) {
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
