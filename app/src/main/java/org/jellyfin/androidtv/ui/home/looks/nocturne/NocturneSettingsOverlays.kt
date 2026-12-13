package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.ember.EmberPivot
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import org.jellyfin.androidtv.ui.settings.SettingItem
import org.jellyfin.androidtv.ui.settings.SettingOption
import org.jellyfin.androidtv.ui.settings.SettingsActions
import org.jellyfin.androidtv.ui.settings.SettingsConfirmation
import org.jellyfin.androidtv.ui.settings.fraction
import org.jellyfin.androidtv.ui.settings.isAssignableKey
import org.jellyfin.androidtv.ui.settings.isClear
import org.jellyfin.androidtv.ui.settings.keyName
import org.jellyfin.androidtv.ui.settings.stepped
import org.jellyfin.androidtv.ui.settings.swatchColor
import org.jellyfin.androidtv.ui.settings.text

private val OptionHeight = 40.dp
private val OptionPadding = 14.dp
private val OptionPaddingVertical = 6.dp
private val OptionGap = 12.dp
private val OptionCheckSize = 18.dp
private val SwatchSize = 16.dp
private val SwatchStroke = 1.dp

/**
 * Where a list of options keeps its focused option, from the top of the list.
 */
private val OptionsPivot = 80.dp

private val SliderHeight = 24.dp
private val SliderTrack = 4.dp
private val SliderKnob = 18.dp

private val QuestionWidth = 520.dp
private val MessageGap = 10.dp
private val ButtonsGap = 28.dp
private val ButtonMinWidth = 150.dp
private val ButtonHeight = 40.dp
private val ButtonGap = 12.dp
private val ButtonPadding = 20.dp

/**
 * A dark panel with a faint purple edge, for what shows in place of the items and for a question.
 */
@Composable
private fun NocturnePanel(
	modifier: Modifier = Modifier,
	horizontalAlignment: Alignment.Horizontal = Alignment.Start,
	content: @Composable ColumnScope.() -> Unit,
) {
	Column(
		horizontalAlignment = horizontalAlignment,
		modifier = modifier
			.background(NocturneSettingsColors.Panel, NocturneSettingsDimens.PanelShape)
			.border(1.dp, NocturneSettingsColors.PanelBorder, NocturneSettingsDimens.PanelShape)
			.padding(NocturneSettingsDimens.PanelPadding),
		content = content,
	)
}

/**
 * The options of a choice, in a panel in place of the items, with a purple check on the chosen ones. OK picks an
 * option (or turns it on or off when several can be picked), Left and Back go back to the items.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NocturneSettingsOptions(
	item: SettingItem.Choice,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val requesters = remember(item.id, item.options.size) { List(item.options.size) { FocusRequester() } }
	val chosen = item.options.indexOfFirst { it.selected }.coerceAtLeast(0)
	val density = LocalDensity.current
	val pivot = remember(density) { EmberPivot(with(density) { OptionsPivot.toPx() }) }

	NocturnePanel(modifier = modifier) {
		Text(
			text = item.title.text(),
			style = NocturneText.RowTitle,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(start = OptionPadding, bottom = OptionGap),
		)

		CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
			Column(
				modifier = Modifier
					.weight(1f, fill = false)
					.fillMaxWidth()
					.onPreviewKeyEvent { event ->
						val down = event.type == KeyEventType.KeyDown
						when (event.key) {
							Key.DirectionLeft -> {
								if (down) actions.dismiss()
								true
							}

							Key.DirectionRight -> true
							else -> false
						}
					}
					.focusGroup()
					.verticalScroll(rememberScrollState()),
			) {
				item.options.forEachIndexed { index, option ->
					NocturneOption(
						option = option,
						onClick = { actions.choose(option) },
						modifier = Modifier
							.focusProperties {
								if (index == 0) up = FocusRequester.Cancel
								if (index == item.options.lastIndex) down = FocusRequester.Cancel
							}
							.focusRequester(requesters[index]),
					)
				}
			}
		}
	}

	if (requesters.isNotEmpty()) InitialFocus(requesters[chosen])
}

/**
 * An option: the chosen ones are white with a purple check, the others grey. A colour shows its swatch.
 */
@Composable
private fun NocturneOption(
	option: SettingOption,
	onClick: () -> Unit,
	modifier: Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) NocturneSettingsColors.Focus else Color.Transparent,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "option",
	)
	val content by animateColorAsState(
		targetValue = when {
			focused -> NocturneSettingsColors.OnFocus
			option.selected -> NocturneColors.TextPrimary
			else -> NocturneColors.TextSecondary
		},
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "option text",
	)

	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.fillMaxWidth()
			.heightIn(min = OptionHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, NocturneSettingsDimens.CategoryShape)
			.padding(horizontal = OptionPadding, vertical = OptionPaddingVertical),
	) {
		Box(modifier = Modifier.size(OptionCheckSize)) {
			if (option.selected) {
				Image(
					painter = painterResource(R.drawable.ic_check),
					contentDescription = null,
					colorFilter = ColorFilter.tint(if (focused) NocturneColors.AccentDeep else NocturneColors.Accent),
					modifier = Modifier.fillMaxSize(),
				)
			}
		}

		option.swatch?.let { NocturneSwatch(it, Modifier.padding(start = OptionGap)) }

		Column(modifier = Modifier.padding(start = OptionGap)) {
			Text(
				text = option.label.text(),
				style = NocturneSettingsText.Item,
				color = content,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
			option.summary?.let { summary ->
				Text(text = summary.text(), style = NocturneSettingsText.Summary, color = content, maxLines = 2)
			}
		}
	}
}

/**
 * A round sample of a colour. A clear colour (none) is only the outline.
 */
@Composable
private fun NocturneSwatch(argb: Long, modifier: Modifier = Modifier) {
	Box(
		modifier = modifier
			.size(SwatchSize)
			.background(if (isClear(argb)) Color.Transparent else swatchColor(argb), CircleShape)
			.border(SwatchStroke, NocturneColors.ChipBorder, CircleShape),
	)
}

/**
 * A slider in a panel in place of the items. Left and Right change it right away; OK and Back go back to the items.
 */
@Composable
internal fun NocturneSettingsSlider(
	item: SettingItem.Slider,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val requester = remember { FocusRequester() }

	NocturnePanel(modifier = modifier) {
		Text(text = item.title.text(), style = NocturneText.RowTitle, maxLines = 2)
		Text(
			text = item.value.text(),
			style = NocturneSettingsText.Large,
			maxLines = 1,
			modifier = Modifier.padding(top = NocturneSettingsDimens.PanelGap),
		)

		NocturneSliderTrack(
			fraction = item.fraction,
			modifier = Modifier
				.padding(top = NocturneSettingsDimens.PanelGap)
				.fillMaxWidth()
				.height(SliderHeight)
				.focusRequester(requester)
				.onPreviewKeyEvent { event ->
					val down = event.type == KeyEventType.KeyDown
					when (event.key) {
						Key.DirectionLeft, Key.DirectionRight -> {
							if (down) actions.slide(item.stepped(forward = event.key == Key.DirectionRight))
							true
						}

						// The slider is the only thing here, focus stays on it
						Key.DirectionUp, Key.DirectionDown -> true
						else -> false
					}
				}
				.emberClickable(actions::dismiss),
		)

		Text(
			text = stringResource(R.string.look_settings_slider_hint),
			style = NocturneSettingsText.Summary,
			color = NocturneColors.TextSecondary,
			modifier = Modifier.padding(top = NocturneSettingsDimens.PanelGap),
		)
		item.summary?.let { summary ->
			Text(
				text = summary.text(),
				style = NocturneSettingsText.Summary,
				color = NocturneColors.TextSecondary,
				modifier = Modifier.padding(top = MessageGap),
			)
		}
	}

	InitialFocus(requester)
}

/**
 * The track of a slider: dim, purple up to the value, with a white knob there.
 */
@Composable
private fun NocturneSliderTrack(fraction: Float, modifier: Modifier) {
	Spacer(
		modifier = modifier.drawBehind {
			val knob = SliderKnob.toPx() / 2
			val track = SliderTrack.toPx()
			val width = size.width - knob * 2
			val y = size.height / 2
			val x = knob + width * fraction.coerceIn(0f, 1f)
			val radius = CornerRadius(track / 2)

			drawRoundRect(NocturneColors.Inactive, Offset(knob, y - track / 2), Size(width, track), radius)
			drawRoundRect(NocturneColors.Accent, Offset(knob, y - track / 2), Size(x - knob, track), radius)
			drawCircle(Color.White, radius = knob, center = Offset(x, y))
		},
	)
}

/**
 * Waits for a button of the remote, in a panel in place of the items: the next button that can be assigned is
 * taken. Reset gives the default button back, Cancel and Back keep the current one.
 */
@Composable
internal fun NocturneSettingsKeyCapture(
	item: SettingItem.KeyCapture,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val reset = remember { FocusRequester() }
	val cancel = remember { FocusRequester() }

	NocturnePanel(
		modifier = modifier
			.onPreviewKeyEvent { event ->
				val keyCode = event.nativeKeyEvent.keyCode
				val down = event.type == KeyEventType.KeyDown
				when {
					isAssignableKey(keyCode) -> {
						if (down) actions.captureKey(keyCode)
						true
					}

					// The two buttons are side by side, and focus stays on them
					event.key == Key.DirectionLeft -> {
						if (down) reset.tryRequestFocus()
						true
					}

					event.key == Key.DirectionRight -> {
						if (down) cancel.tryRequestFocus()
						true
					}

					else -> event.key == Key.DirectionUp || event.key == Key.DirectionDown
				}
			}
			.focusGroup(),
	) {
		Text(text = item.title.text(), style = NocturneText.RowTitle, maxLines = 2)
		Text(
			text = stringResource(R.string.pref_button_remapping_description),
			style = NocturneText.Synopsis,
			modifier = Modifier.padding(top = NocturneSettingsDimens.PanelGap),
		)
		Text(
			text = keyName(LocalContext.current, item.keyCode),
			style = NocturneSettingsText.Large,
			maxLines = 1,
			modifier = Modifier.padding(top = NocturneSettingsDimens.PanelGap),
		)

		Row(
			horizontalArrangement = Arrangement.spacedBy(ButtonGap),
			modifier = Modifier.padding(top = ButtonsGap),
		) {
			NocturneDialogButton(stringResource(R.string.lbl_Reset), actions::resetKey, Modifier.focusRequester(reset))
			NocturneDialogButton(stringResource(R.string.lbl_cancel), actions::dismiss, Modifier.focusRequester(cancel))
		}
	}

	InitialFocus(cancel)
}

/**
 * A question in a panel over the dimmed screen, with the cancel button focused first. Back cancels too.
 */
@Composable
internal fun NocturneSettingsConfirmation(
	confirmation: SettingsConfirmation,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val cancel = remember { FocusRequester() }

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.fillMaxSize()
			.background(NocturneSettingsColors.Scrim),
	) {
		NocturnePanel(
			horizontalAlignment = Alignment.CenterHorizontally,
			modifier = Modifier.width(QuestionWidth),
		) {
			Text(
				text = confirmation.question.text(),
				style = NocturneSettingsText.Large,
				textAlign = TextAlign.Center,
			)
			confirmation.message?.let { message ->
				Text(
					text = message.text(),
					style = NocturneText.Synopsis,
					textAlign = TextAlign.Center,
					modifier = Modifier.padding(top = MessageGap),
				)
			}

			Row(
				horizontalArrangement = Arrangement.spacedBy(ButtonGap),
				modifier = Modifier
					.padding(top = ButtonsGap)
					.focusGroup(),
			) {
				NocturneDialogButton(confirmation.cancel.text(), actions::dismiss, Modifier.focusRequester(cancel))
				NocturneDialogButton(confirmation.confirm.text(), actions::confirm)
			}
		}
	}

	InitialFocus(cancel)
}

/**
 * A button of a panel: solid white with dark text while focused, dark grey with white text otherwise.
 */
@Composable
private fun NocturneDialogButton(
	text: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) NocturneSettingsColors.Focus else NocturneColors.Button,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "button",
	)
	val content by animateColorAsState(
		targetValue = if (focused) NocturneSettingsColors.OnFocus else NocturneColors.TextPrimary,
		animationSpec = tween(NOCTURNE_SETTINGS_FOCUS_MILLIS),
		label = "button text",
	)

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.widthIn(min = ButtonMinWidth)
			.height(ButtonHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, NocturneSettingsDimens.ButtonShape)
			.padding(horizontal = ButtonPadding),
	) {
		Text(text = text, style = NocturneText.Button, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
	}
}
