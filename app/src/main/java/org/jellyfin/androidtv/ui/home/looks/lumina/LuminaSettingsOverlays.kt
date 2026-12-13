@file:OptIn(ExperimentalFoundationApi::class)

package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import org.jellyfin.androidtv.ui.settings.SettingItem
import org.jellyfin.androidtv.ui.settings.SettingOption
import org.jellyfin.androidtv.ui.settings.SettingsActions
import org.jellyfin.androidtv.ui.settings.SettingsConfirmation
import org.jellyfin.androidtv.ui.settings.SettingsOverlay
import org.jellyfin.androidtv.ui.settings.fraction
import org.jellyfin.androidtv.ui.settings.isAssignableKey
import org.jellyfin.androidtv.ui.settings.isClear
import org.jellyfin.androidtv.ui.settings.keyName
import org.jellyfin.androidtv.ui.settings.stepped
import org.jellyfin.androidtv.ui.settings.swatchColor
import org.jellyfin.androidtv.ui.settings.text

private val DialogPadding = 22.dp
private val DialogMaxHeight = 460.dp
private val OptionsWidth = 440.dp
private val SliderWidth = 480.dp
private val QuestionWidth = 520.dp
private val TitleGap = 12.dp
private val PanelGap = 16.dp

/**
 * Room above and below the options for a focused one, which grows a little, and how close it comes to the edges
 * of the list before the list scrolls.
 */
private val OptionsFocusRoom = 6.dp
private val OptionsMargin = 24.dp
private val OptionGap = 14.dp
private val CheckSize = 20.dp
private val SwatchSize = 18.dp
private val SwatchStroke = 1.dp

private val SliderHeight = 24.dp
private val SliderTrack = 4.dp
private val SliderKnob = 18.dp

private val ButtonsGap = 28.dp
private val ButtonGap = 16.dp
private val ButtonMinWidth = 160.dp
private val ButtonPadding = 24.dp

/**
 * The buttons that click a focused element: OK on a remote, Enter on a keyboard.
 */
private val ClickKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * What shows over a page: a panel in the middle of the screen, over the dimmed page. Back closes it.
 */
@Composable
internal fun LuminaSettingsOverlay(
	overlay: SettingsOverlay,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.fillMaxSize()
			.background(LuminaSettingsColors.Scrim),
	) {
		when (overlay) {
			is SettingsOverlay.Options -> LuminaSettingsOptions(overlay.item, actions)
			is SettingsOverlay.Slider -> LuminaSettingsSlider(overlay.item, actions)
			is SettingsOverlay.KeyCapture -> LuminaSettingsKeyCapture(overlay.item, actions)
			is SettingsOverlay.Confirm -> LuminaSettingsConfirmation(overlay.confirmation, actions)
		}
	}
}

/**
 * The rounded dark blue panel of a choice, a slider or a question, [panelWidth] wide.
 */
private fun Modifier.luminaDialog(panelWidth: Dp): Modifier = this
	.width(panelWidth)
	.background(LuminaSettingsColors.Dialog, LuminaSettingsShapes.Dialog)
	.border(1.dp, LuminaSettingsColors.DialogBorder, LuminaSettingsShapes.Dialog)
	.padding(DialogPadding)

/**
 * The options of a choice on a panel, with a check mark on the chosen ones and focus on the first chosen one. OK
 * picks an option (or turns it on or off when several can be picked), Back closes the panel.
 */
@Composable
private fun LuminaSettingsOptions(
	item: SettingItem.Choice,
	actions: SettingsActions,
) {
	val requesters = remember(item.id, item.options.size) { List(item.options.size) { FocusRequester() } }
	val chosen = item.options.indexOfFirst { it.selected }.coerceAtLeast(0)
	val density = LocalDensity.current
	val scrollSpec = remember(density) {
		with(density) { LuminaRowScrollSpec(OptionsMargin.toPx(), OptionsMargin.toPx()) }
	}

	Column(
		modifier = Modifier
			.heightIn(max = DialogMaxHeight)
			.luminaDialog(OptionsWidth),
	) {
		Text(
			text = item.title.text(),
			style = LuminaSettingsText.Name,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(
				start = LuminaSettingsDimens.TextStart,
				end = LuminaSettingsDimens.TextStart,
				bottom = TitleGap - OptionsFocusRoom,
			),
		)

		CompositionLocalProvider(LocalBringIntoViewSpec provides scrollSpec) {
			Column(
				modifier = Modifier
					.weight(1f, fill = false)
					// The options are one column on a panel: focus stays in it
					.onPreviewKeyEvent { event -> event.key == Key.DirectionLeft || event.key == Key.DirectionRight }
					.focusGroup()
					.verticalScroll(rememberScrollState())
					.padding(vertical = OptionsFocusRoom),
			) {
				item.options.forEachIndexed { index, option ->
					LuminaOptionRow(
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
 * An option: its name and what it means, a blue check mark at the end when it is chosen. A colour shows its
 * swatch before the name.
 */
@Composable
private fun LuminaOptionRow(
	option: SettingOption,
	onClick: () -> Unit,
	modifier: Modifier,
) {
	LuminaSettingsRow(onClick = onClick, modifier = modifier) {
		option.swatch?.let { LuminaSwatch(it, Modifier.padding(end = OptionGap)) }

		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = option.label.text(),
				style = LuminaSettingsText.Item,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
			option.summary?.let { summary ->
				Text(text = summary.text(), style = LuminaText.Meta, maxLines = 2, overflow = TextOverflow.Ellipsis)
			}
		}

		Box(
			modifier = Modifier
				.padding(start = OptionGap)
				.size(CheckSize),
		) {
			if (option.selected) {
				Icon(
					painter = painterResource(R.drawable.lumina_ic_check),
					contentDescription = null,
					tint = LuminaSettingsColors.Accent,
					modifier = Modifier.fillMaxSize(),
				)
			}
		}
	}
}

/**
 * A round sample of a colour. A clear colour (none) is only the outline.
 */
@Composable
private fun LuminaSwatch(argb: Long, modifier: Modifier = Modifier) {
	Box(
		modifier = modifier
			.size(SwatchSize)
			.background(if (isClear(argb)) Color.Transparent else swatchColor(argb), CircleShape)
			.border(SwatchStroke, LuminaColors.TextSecondary, CircleShape),
	)
}

/**
 * A slider on a panel. Left and Right change it right away; OK and Back close the panel.
 */
@Composable
private fun LuminaSettingsSlider(
	item: SettingItem.Slider,
	actions: SettingsActions,
) {
	val requester = remember { FocusRequester() }
	val pressed = remember { mutableStateOf(false) }

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier.luminaDialog(SliderWidth),
	) {
		Text(
			text = item.title.text(),
			style = LuminaSettingsText.Name,
			textAlign = TextAlign.Center,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
		)
		Text(
			text = item.value.text(),
			style = LuminaSettingsText.Large,
			maxLines = 1,
			modifier = Modifier.padding(top = PanelGap),
		)

		LuminaSliderTrack(
			fraction = item.fraction,
			modifier = Modifier
				.padding(top = PanelGap)
				.fillMaxWidth()
				.height(SliderHeight)
				.focusRequester(requester)
				.onPreviewKeyEvent { event -> handleSliderKey(event, item, actions, pressed) }
				.focusable(),
		)

		Text(
			text = stringResource(R.string.look_settings_slider_hint),
			style = LuminaText.Meta,
			textAlign = TextAlign.Center,
			modifier = Modifier.padding(top = PanelGap),
		)
		item.summary?.let { summary ->
			Text(
				text = summary.text(),
				style = LuminaText.Meta,
				textAlign = TextAlign.Center,
				modifier = Modifier.padding(top = TitleGap / 2),
			)
		}
	}

	InitialFocus(requester)
}

/**
 * The keys of a slider: Left and Right move it, OK closes it, and focus stays on it. Only a press of OK that started
 * on the slider closes it ([pressed] remembers it), not the release of the one that opened it.
 */
private fun handleSliderKey(
	event: KeyEvent,
	item: SettingItem.Slider,
	actions: SettingsActions,
	pressed: MutableState<Boolean>,
): Boolean {
	val down = event.type == KeyEventType.KeyDown
	return when (event.key) {
		Key.DirectionLeft, Key.DirectionRight -> {
			if (down) actions.slide(item.stepped(forward = event.key == Key.DirectionRight))
			true
		}

		// The slider is the only thing here, focus stays on it
		Key.DirectionUp, Key.DirectionDown -> true
		in ClickKeys -> {
			if (down) {
				pressed.value = true
			} else if (event.type == KeyEventType.KeyUp && pressed.value) {
				pressed.value = false
				actions.dismiss()
			}
			true
		}

		else -> false
	}
}

/**
 * The track of a slider: grey, blue up to the value, with a white knob there.
 */
@Composable
private fun LuminaSliderTrack(fraction: Float, modifier: Modifier) {
	Spacer(
		modifier = modifier.drawBehind {
			val knob = SliderKnob.toPx() / 2
			val track = SliderTrack.toPx()
			val width = size.width - knob * 2
			val y = size.height / 2
			val x = knob + width * fraction.coerceIn(0f, 1f)
			val radius = CornerRadius(track / 2)

			drawRoundRect(LuminaColors.ProgressTrack, Offset(knob, y - track / 2), Size(width, track), radius)
			drawRoundRect(LuminaSettingsColors.Accent, Offset(knob, y - track / 2), Size(x - knob, track), radius)
			drawCircle(LuminaColors.TextPrimary, radius = knob, center = Offset(x, y))
		},
	)
}

/**
 * Waits for a button of the remote on a panel: the next button that can be assigned is taken. Reset gives the
 * default button back, Cancel and Back keep the current one.
 */
@Composable
private fun LuminaSettingsKeyCapture(
	item: SettingItem.KeyCapture,
	actions: SettingsActions,
) {
	val reset = remember { FocusRequester() }
	val cancel = remember { FocusRequester() }

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier
			.luminaDialog(SliderWidth)
			.onPreviewKeyEvent { event -> handleKeyCapture(event, actions, reset, cancel) }
			.focusGroup(),
	) {
		Text(
			text = item.title.text(),
			style = LuminaSettingsText.Name,
			textAlign = TextAlign.Center,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
		)
		Text(
			text = stringResource(R.string.pref_button_remapping_description),
			style = LuminaText.Meta,
			textAlign = TextAlign.Center,
			modifier = Modifier.padding(top = TitleGap),
		)
		Text(
			text = keyName(LocalContext.current, item.keyCode),
			style = LuminaSettingsText.Large,
			maxLines = 1,
			modifier = Modifier.padding(top = PanelGap),
		)

		Row(
			horizontalArrangement = Arrangement.spacedBy(ButtonGap),
			modifier = Modifier.padding(top = ButtonsGap),
		) {
			LuminaDialogButton(
				text = stringResource(R.string.lbl_Reset),
				onClick = actions::resetKey,
				modifier = Modifier.focusRequester(reset),
			)
			LuminaDialogButton(
				text = stringResource(R.string.lbl_cancel),
				onClick = actions::dismiss,
				modifier = Modifier.focusRequester(cancel),
			)
		}
	}

	InitialFocus(cancel)
}

/**
 * The keys of a key capture: a button that can be assigned is taken, Left and Right move between the two buttons,
 * and focus stays on them.
 */
private fun handleKeyCapture(
	event: KeyEvent,
	actions: SettingsActions,
	reset: FocusRequester,
	cancel: FocusRequester,
): Boolean {
	val keyCode = event.nativeKeyEvent.keyCode
	val down = event.type == KeyEventType.KeyDown
	return when {
		isAssignableKey(keyCode) -> {
			if (down) actions.captureKey(keyCode)
			true
		}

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

/**
 * A question on a panel, with the cancel button focused first. Back cancels too.
 */
@Composable
private fun LuminaSettingsConfirmation(
	confirmation: SettingsConfirmation,
	actions: SettingsActions,
) {
	val cancel = remember { FocusRequester() }

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier.luminaDialog(QuestionWidth),
	) {
		Text(text = confirmation.question.text(), style = LuminaSettingsText.Large, textAlign = TextAlign.Center)
		confirmation.message?.let { message ->
			Text(
				text = message.text(),
				style = LuminaText.Message,
				textAlign = TextAlign.Center,
				modifier = Modifier.padding(top = TitleGap),
			)
		}

		Row(
			horizontalArrangement = Arrangement.spacedBy(ButtonGap),
			modifier = Modifier
				.padding(top = ButtonsGap)
				// The two buttons are side by side, and focus stays on them
				.onPreviewKeyEvent { event -> event.key == Key.DirectionUp || event.key == Key.DirectionDown }
				.focusGroup(),
		) {
			LuminaDialogButton(
				text = confirmation.cancel.text(),
				onClick = actions::dismiss,
				modifier = Modifier
					.focusProperties { left = FocusRequester.Cancel }
					.focusRequester(cancel),
			)
			LuminaDialogButton(
				text = confirmation.confirm.text(),
				onClick = actions::confirm,
				modifier = Modifier.focusProperties { right = FocusRequester.Cancel },
			)
		}
	}

	InitialFocus(cancel)
}

/**
 * A button of a panel, like the buttons of the hero: see-through white, and white with dark text while focused.
 */
@Composable
private fun LuminaDialogButton(
	text: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Button(
		onClick = onClick,
		modifier = modifier
			.height(LuminaSizes.Button)
			.widthIn(min = ButtonMinWidth),
		scale = ButtonDefaults.scale(focusedScale = 1f),
		shape = ButtonDefaults.shape(shape = LuminaShapes.Button),
		colors = ButtonDefaults.colors(
			containerColor = LuminaColors.Button,
			contentColor = LuminaColors.TextPrimary,
			focusedContainerColor = LuminaColors.TextPrimary,
			focusedContentColor = LuminaColors.Background,
			pressedContainerColor = LuminaColors.TextPrimary,
			pressedContentColor = LuminaColors.Background,
		),
		contentPadding = PaddingValues(horizontal = ButtonPadding),
	) {
		Text(
			text = text,
			style = LuminaSettingsText.Button,
			textAlign = TextAlign.Center,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
	}
}
