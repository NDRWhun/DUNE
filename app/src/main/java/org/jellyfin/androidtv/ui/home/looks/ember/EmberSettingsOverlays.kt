package org.jellyfin.androidtv.ui.home.looks.ember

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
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

private val OptionPaddingVertical = 6.dp
private val OptionGap = 12.dp
private val OptionCheckSize = 18.dp
private val SwatchSize = 16.dp
private val SwatchStroke = 1.dp
private val OverlayGap = 16.dp
private val TitleGap = 8.dp

private val SliderHeight = 24.dp
private val SliderTrack = 4.dp
private val SliderKnob = 16.dp

/**
 * The question of a confirmation, the value of a slider and the button of a key capture.
 */
private val LargeText = TextStyle(
	fontFamily = LookFonts.Inter,
	fontWeight = FontWeight.Bold,
	fontSize = 28.sp,
	color = EmberColors.TextPrimary,
)

/**
 * Puts the first line of a question at y 200.
 */
private val QuestionTop = 183.dp
private val QuestionSide = 88.dp
private val MessageWidth = 600.dp
private val MessageGap = 12.dp
private val ButtonsGap = 40.dp
private val ButtonWidth = 200.dp
private val ButtonHeight = 40.dp
private val ButtonGap = 16.dp
private val ButtonPadding = 8.dp
private val ButtonShape = RoundedCornerShape(4.dp)

/**
 * The options of a choice, in place of the items: pills like the categories, with a check on the chosen ones.
 * OK picks an option (or turns it on or off when several can be picked), Left and Back go back to the items.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EmberSettingsOptions(
	item: SettingItem.Choice,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val requesters = remember(item.id, item.options.size) { List(item.options.size) { FocusRequester() } }
	val chosen = item.options.indexOfFirst { it.selected }.coerceAtLeast(0)
	val density = LocalDensity.current
	val pivot = remember(density) { EmberPivot(with(density) { EmberSettingsDimens.ListPivot.toPx() }) }

	Column(modifier = modifier) {
		Text(
			text = item.title.text(),
			style = EmberText.RowTitle,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(
				start = EmberSettingsDimens.ItemPadding,
				top = EmberSettingsDimens.ListTop,
				bottom = TitleGap,
			),
		)

		CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
			Column(
				modifier = Modifier
					.fillMaxSize()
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
					.verticalScroll(rememberScrollState())
					.padding(bottom = EmberSettingsDimens.ListBottom),
			) {
				item.options.forEachIndexed { index, option ->
					EmberOptionPill(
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
 * An option: the chosen ones are white with a check, the others grey. A colour shows its swatch.
 */
@Composable
private fun EmberOptionPill(
	option: SettingOption,
	onClick: () -> Unit,
	modifier: Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) EmberColors.TextPrimary else Color.Transparent,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "option",
	)
	val content by animateColorAsState(
		targetValue = when {
			focused -> EmberColors.Background
			option.selected -> EmberColors.TextPrimary
			else -> EmberColors.TextSecondary
		},
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "option text",
	)

	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.fillMaxWidth()
			.heightIn(min = EmberDimens.MenuPillHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, EmberSettingsDimens.ItemShape)
			.padding(horizontal = EmberSettingsDimens.ItemPadding, vertical = OptionPaddingVertical),
	) {
		Box(modifier = Modifier.size(OptionCheckSize)) {
			if (option.selected) {
				Image(
					painter = painterResource(R.drawable.ic_check),
					contentDescription = null,
					colorFilter = ColorFilter.tint(content),
					modifier = Modifier.fillMaxSize(),
				)
			}
		}

		option.swatch?.let { EmberSwatch(it, Modifier.padding(start = OptionGap)) }

		Column(modifier = Modifier.padding(start = OptionGap)) {
			Text(
				text = option.label.text(),
				style = EmberText.RowTitle,
				color = content,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
			option.summary?.let { summary ->
				Text(text = summary.text(), style = EmberText.Meta, color = content, maxLines = 2)
			}
		}
	}
}

/**
 * A round sample of a colour. A clear colour (none) is only the outline.
 */
@Composable
private fun EmberSwatch(argb: Long, modifier: Modifier = Modifier) {
	Box(
		modifier = modifier
			.size(SwatchSize)
			.background(if (isClear(argb)) Color.Transparent else swatchColor(argb), CircleShape)
			.border(SwatchStroke, EmberColors.TextSecondary, CircleShape),
	)
}

/**
 * A slider in place of the items. Left and Right change it right away; OK and Back go back to the items.
 */
@Composable
internal fun EmberSettingsSlider(
	item: SettingItem.Slider,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val requester = remember { FocusRequester() }

	Column(
		modifier = modifier.padding(
			start = EmberSettingsDimens.ItemPadding,
			end = EmberSettingsDimens.ItemPadding,
			top = EmberSettingsDimens.ListTop,
		),
	) {
		Text(text = item.title.text(), style = EmberText.RowTitle, maxLines = 2)
		Text(text = item.value.text(), style = LargeText, maxLines = 1, modifier = Modifier.padding(top = OverlayGap))

		EmberSliderTrack(
			fraction = item.fraction,
			modifier = Modifier
				.padding(top = OverlayGap)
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
			style = EmberText.Meta,
			color = EmberColors.TextSecondary,
			modifier = Modifier.padding(top = OverlayGap),
		)
		item.summary?.let { summary ->
			Text(
				text = summary.text(),
				style = EmberText.Meta,
				color = EmberColors.TextSecondary,
				modifier = Modifier.padding(top = TitleGap),
			)
		}
	}

	InitialFocus(requester)
}

/**
 * The track of a slider: grey, white up to the value, with a white knob there.
 */
@Composable
private fun EmberSliderTrack(fraction: Float, modifier: Modifier) {
	Spacer(
		modifier = modifier.drawBehind {
			val knob = SliderKnob.toPx() / 2
			val track = SliderTrack.toPx()
			val width = size.width - knob * 2
			val y = size.height / 2
			val x = knob + width * fraction.coerceIn(0f, 1f)
			val radius = CornerRadius(track / 2)

			drawRoundRect(EmberColors.ProgressTrack, Offset(knob, y - track / 2), Size(width, track), radius)
			drawRoundRect(EmberColors.TextPrimary, Offset(knob, y - track / 2), Size(x - knob, track), radius)
			drawCircle(EmberColors.TextPrimary, radius = knob, center = Offset(x, y))
		},
	)
}

/**
 * Waits for a button of the remote in place of the items: the next button that can be assigned is taken. Reset
 * gives the default button back, Cancel and Back keep the current one.
 */
@Composable
internal fun EmberSettingsKeyCapture(
	item: SettingItem.KeyCapture,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val reset = remember { FocusRequester() }
	val cancel = remember { FocusRequester() }

	Column(
		modifier = modifier
			.padding(
				start = EmberSettingsDimens.ItemPadding,
				end = EmberSettingsDimens.ItemPadding,
				top = EmberSettingsDimens.ListTop,
			)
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
		Text(text = item.title.text(), style = EmberText.RowTitle, maxLines = 2)
		Text(
			text = stringResource(R.string.pref_button_remapping_description),
			style = EmberText.Synopsis,
			modifier = Modifier.padding(top = OverlayGap),
		)
		Text(
			text = keyName(LocalContext.current, item.keyCode),
			style = LargeText,
			maxLines = 1,
			modifier = Modifier.padding(top = OverlayGap),
		)

		Row(
			horizontalArrangement = Arrangement.spacedBy(EmberDimens.ProfileButtonGap),
			modifier = Modifier.padding(top = OverlayGap),
		) {
			EmberPill(
				text = stringResource(R.string.lbl_Reset),
				selected = true,
				onClick = actions::resetKey,
				modifier = Modifier.focusRequester(reset),
			)
			EmberPill(
				text = stringResource(R.string.lbl_cancel),
				selected = true,
				onClick = actions::dismiss,
				modifier = Modifier.focusRequester(cancel),
			)
		}
	}

	InitialFocus(cancel)
}

/**
 * A question over the whole screen, with the cancel button focused first. Back cancels too.
 */
@Composable
internal fun EmberSettingsConfirmation(
	confirmation: SettingsConfirmation,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	val cancel = remember { FocusRequester() }

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = modifier
			.fillMaxSize()
			.background(EmberColors.Background)
			.padding(start = QuestionSide, end = QuestionSide, top = QuestionTop),
	) {
		Text(text = confirmation.question.text(), style = LargeText, textAlign = TextAlign.Center)
		confirmation.message?.let { message ->
			Text(
				text = message.text(),
				style = EmberText.Message,
				textAlign = TextAlign.Center,
				modifier = Modifier
					.padding(top = MessageGap)
					.widthIn(max = MessageWidth),
			)
		}

		Row(
			horizontalArrangement = Arrangement.spacedBy(ButtonGap),
			modifier = Modifier
				.padding(top = ButtonsGap)
				.focusGroup(),
		) {
			EmberDialogButton(confirmation.cancel.text(), actions::dismiss, Modifier.focusRequester(cancel))
			EmberDialogButton(confirmation.confirm.text(), actions::confirm)
		}
	}

	InitialFocus(cancel)
}

/**
 * A button of a question: white with black text while focused, grey with white text otherwise.
 */
@Composable
private fun EmberDialogButton(
	text: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) EmberColors.TextPrimary else EmberColors.ProgressTrack,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "button",
	)
	val content by animateColorAsState(
		targetValue = if (focused) EmberColors.Background else EmberColors.TextPrimary,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "button text",
	)

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.size(ButtonWidth, ButtonHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, ButtonShape)
			.padding(horizontal = ButtonPadding),
	) {
		Text(text = text, style = EmberText.RowTitle, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
	}
}
