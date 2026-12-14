package org.jellyfin.androidtv.ui.base

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.core.graphics.ColorUtils
import androidx.core.widget.TextViewCompat
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.util.dp

/**
 * The plain widgets of the old screens (buttons, text fields, titles and text) in a look, from the theme attributes
 * of the activity (attrs.xml). Only for the looks: the legacy Classic look keeps the widgets of its layouts.
 */
object LookWidgets {
	/**
	 * The fill of an action button (actionButton* attributes): its colour, and with focus the focus colour and
	 * outline of the look.
	 */
	@JvmStatic
	fun actionButtonBackground(context: Context, @AttrRes rounding: Int = R.attr.actionButtonRounding): Drawable {
		val radius = LookViews.dimension(context, rounding, 0f)
		val border = LookViews.dimension(context, R.attr.actionButtonFocusedBorderWidth, 0f)
		fun shape(@AttrRes fill: Int, outline: Boolean) = GradientDrawable().apply {
			setColor(LookViews.color(context, fill, Color.TRANSPARENT))
			cornerRadius = radius
			if (outline && border > 0f) {
				setStroke(border.toInt(), LookViews.color(context, R.attr.actionButtonFocusedBorderColor, Color.WHITE))
			}
		}

		return StateListDrawable().apply {
			setEnterFadeDuration(context.resources.getInteger(R.integer.button_fade_duration))
			setExitFadeDuration(context.resources.getInteger(R.integer.button_fade_duration))
			addState(intArrayOf(android.R.attr.state_focused), shape(R.attr.actionButtonFocusedBackground, true))
			addState(intArrayOf(android.R.attr.state_pressed), shape(R.attr.actionButtonFocusedBackground, true))
			addState(intArrayOf(), shape(R.attr.actionButtonBackground, false))
		}
	}

	/**
	 * The label and icon of an action button: the focus text colour with focus, the accent colour when it is on
	 * (activated, like a favourite), faded while disabled.
	 */
	@JvmStatic
	fun actionButtonContent(context: Context): ColorStateList {
		val normal = LookViews.color(context, R.attr.actionButtonTextColor, Color.WHITE)
		return ColorStateList(
			arrayOf(
				intArrayOf(-android.R.attr.state_enabled),
				intArrayOf(android.R.attr.state_focused),
				intArrayOf(android.R.attr.state_activated),
				intArrayOf(),
			),
			intArrayOf(
				// Opaque: a tint with alpha doesn't dim every icon drawable the same way
				ColorUtils.blendARGB(Color.BLACK, normal, DISABLED_AMOUNT),
				LookViews.color(context, R.attr.actionButtonFocusedTextColor, Color.BLACK),
				LookViews.color(context, R.attr.accentColor, Color.WHITE),
				normal,
			),
		)
	}

	/**
	 * A button with a text (and maybe an icon) as an action button of the look, in the look's font.
	 */
	@JvmStatic
	fun styleButton(button: TextView) {
		val context = button.context
		button.background = actionButtonBackground(context)
		button.foreground = null
		val content = actionButtonContent(context)
		button.setTextColor(content)
		TextViewCompat.setCompoundDrawableTintList(button, content)
		button.isAllCaps = LookViews.getBoolean(context, R.attr.actionButtonAllCaps, false)
		if (button.isAllCaps) button.letterSpacing = 0.06f
		button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
		button.minHeight = 40.dp(context)
		button.minimumHeight = 40.dp(context)
		button.setPadding(18.dp(context), button.paddingTop, 18.dp(context), button.paddingBottom)
		LookViews.applyFont(button, R.attr.lookTitleFont)
	}

	/**
	 * An icon of an action button, see [actionButtonContent].
	 */
	@JvmStatic
	fun styleIcon(icon: ImageView) {
		icon.imageTintList = actionButtonContent(icon.context)
	}

	/**
	 * A round icon button (the controls of the music player, the buttons of a popup): nothing until it has focus,
	 * then the focus fill and outline of the look's action buttons; the icon in [actionButtonContent].
	 */
	@JvmStatic
	fun styleIconButton(button: ImageView) {
		val context = button.context
		val border = LookViews.dimension(context, R.attr.actionButtonFocusedBorderWidth, 0f)
		val focused = GradientDrawable().apply {
			shape = GradientDrawable.OVAL
			setColor(LookViews.color(context, R.attr.actionButtonFocusedBackground, Color.WHITE))
			if (border > 0f) setStroke(border.toInt(), LookViews.color(context, R.attr.actionButtonFocusedBorderColor, Color.WHITE))
		}
		button.background = StateListDrawable().apply {
			setEnterFadeDuration(context.resources.getInteger(R.integer.button_fade_duration))
			setExitFadeDuration(context.resources.getInteger(R.integer.button_fade_duration))
			addState(intArrayOf(android.R.attr.state_focused), focused)
			addState(intArrayOf(), GradientDrawable().apply { setColor(Color.TRANSPARENT) })
		}
		button.foreground = null
		styleIcon(button)
	}

	/**
	 * A text field: a panel of the look, outlined in the look's focus colour with focus.
	 */
	@JvmStatic
	fun styleInput(input: EditText) {
		val context = input.context
		val radius = LookViews.dimension(context, R.attr.actionButtonRounding, 0f)
		fun shape(@AttrRes stroke: Int, width: Int) = GradientDrawable().apply {
			setColor(LookViews.color(context, R.attr.surfaceBackground, Color.DKGRAY))
			cornerRadius = radius
			setStroke(width, LookViews.color(context, stroke, Color.WHITE))
		}

		input.background = StateListDrawable().apply {
			addState(intArrayOf(android.R.attr.state_focused), shape(R.attr.focusBorderColor, 2.dp(context)))
			addState(intArrayOf(), shape(R.attr.dividerColor, 1.dp(context)))
		}
		input.foreground = null
		input.setTextColor(LookViews.color(context, R.attr.primaryTextColor, Color.WHITE))
		input.setHintTextColor(LookViews.color(context, R.attr.secondaryTextColor, Color.GRAY))
		input.setPadding(12.dp(context), 10.dp(context), 12.dp(context), 10.dp(context))
		LookViews.applyBodyFont(input)
	}

	/**
	 * A title of a screen in the look's title font and main text colour, [size] in sp.
	 */
	@JvmStatic
	fun styleTitle(title: TextView, size: Float) {
		title.setTextColor(LookViews.color(title.context, R.attr.primaryTextColor, Color.WHITE))
		title.setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
		title.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
		LookViews.applyTitleFont(title)
	}

	/**
	 * Text in the look's body font: the main text colour, or the supporting one with [secondary].
	 */
	@JvmStatic
	@JvmOverloads
	fun styleText(text: TextView, secondary: Boolean = true) {
		text.setTextColor(LookViews.color(text.context, if (secondary) R.attr.secondaryTextColor else R.attr.primaryTextColor, Color.WHITE))
		text.setLinkTextColor(LookViews.color(text.context, R.attr.primaryTextColor, Color.WHITE))
		text.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
		LookViews.applyBodyFont(text)
	}

	private const val DISABLED_AMOUNT = 0.4f
}
