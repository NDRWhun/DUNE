package org.jellyfin.androidtv.ui.settings

import android.content.Context
import android.view.KeyEvent
import androidx.compose.ui.graphics.Color
import org.jellyfin.androidtv.ui.preference.custom.ButtonRemapPreference
import kotlin.math.roundToInt

/**
 * Moves a slider [position] onto its steps, within its range.
 */
internal fun snapSlider(position: Int, min: Int, max: Int, step: Int): Int {
	val clamped = position.coerceIn(min, max)
	if (step <= 0) return clamped
	val steps = ((clamped - min).toFloat() / step).roundToInt()
	return (min + steps * step).coerceAtMost(max)
}

/**
 * The position one step from the current one: forward when [forward], else back.
 */
internal fun SettingItem.Slider.stepped(forward: Boolean) =
	snapSlider(position + if (forward) step else -step, min, max, step)

/**
 * How far along its range a slider is, from 0 to 1.
 */
internal val SettingItem.Slider.fraction: Float
	get() = if (max <= min) 0f else (position.coerceIn(min, max) - min).toFloat() / (max - min)

/**
 * True for an item that does something on OK, so it can take focus. Information, the subtitle sample and the
 * profile can't, nor an item that can't be changed right now.
 */
internal val SettingItem.interactive: Boolean
	get() = enabled && this !is SettingItem.Info && this !is SettingItem.SubtitlePreview && this !is SettingItem.Profile

/**
 * Buttons that move focus, select or leave, and the volume and power buttons of the TV. They can't be assigned to
 * anything else.
 */
private val RESERVED_KEYS = setOf(
	KeyEvent.KEYCODE_BACK,
	KeyEvent.KEYCODE_HOME,
	KeyEvent.KEYCODE_APP_SWITCH,
	KeyEvent.KEYCODE_DPAD_CENTER,
	KeyEvent.KEYCODE_DPAD_UP,
	KeyEvent.KEYCODE_DPAD_DOWN,
	KeyEvent.KEYCODE_DPAD_LEFT,
	KeyEvent.KEYCODE_DPAD_RIGHT,
	KeyEvent.KEYCODE_ENTER,
	KeyEvent.KEYCODE_NUMPAD_ENTER,
	KeyEvent.KEYCODE_VOLUME_UP,
	KeyEvent.KEYCODE_VOLUME_DOWN,
	KeyEvent.KEYCODE_VOLUME_MUTE,
	KeyEvent.KEYCODE_POWER,
)

/**
 * True for a button of the remote that can be assigned, like the captions button.
 */
internal fun isAssignableKey(keyCode: Int) = keyCode != KeyEvent.KEYCODE_UNKNOWN && keyCode !in RESERVED_KEYS

/**
 * The name of a button of the remote, like "Captions", the same as the old settings showed.
 */
internal fun keyName(context: Context, keyCode: Int): String =
	ButtonRemapPreference.ButtonRemapSummaryProvider.instance.getKeycodeName(context, keyCode).toString()

/**
 * A colour of the settings (ARGB) for drawing.
 */
internal fun swatchColor(argb: Long) = Color(argb)

/**
 * True for a colour that can't be seen, like the "None" choice.
 */
internal fun isClear(argb: Long) = alpha(argb) == 0
