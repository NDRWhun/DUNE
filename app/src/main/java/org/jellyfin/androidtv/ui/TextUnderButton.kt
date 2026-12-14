package org.jellyfin.androidtv.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.setPadding
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.databinding.TextUnderButtonBinding
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.util.dp

class TextUnderButton @JvmOverloads constructor(
	context: Context,
	attrs: AttributeSet? = null,
	defStyleAttr: Int = 0,
	defStyleRes: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr, defStyleRes) {
	val binding = TextUnderButtonBinding.inflate(LayoutInflater.from(context), this, true)

	init {
		isFocusable = true
		isFocusableInTouchMode = true
		descendantFocusability = FOCUS_BLOCK_DESCENDANTS
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) defaultFocusHighlightEnabled = false
		if (LookViews.isLook(context)) styleLook()
	}

	/**
	 * The button in a look: the action buttons of the look (actionButton* attributes, like the buttons of the details
	 * page), the label under it in the look's font, brighter with focus.
	 */
	private fun styleLook() {
		val rounding = LookViews.dimension(context, R.attr.actionButtonRounding, 0f)
		val border = LookViews.dimension(context, R.attr.actionButtonFocusedBorderWidth, 0f)
		fun shape(fill: Int, stroke: Int) = GradientDrawable().apply {
			setColor(LookViews.color(context, fill, Color.TRANSPARENT))
			cornerRadius = rounding
			if (stroke != 0 && border > 0f) setStroke(border.toInt(), LookViews.color(context, stroke, Color.WHITE))
		}

		binding.imageButton.background = StateListDrawable().apply {
			setEnterFadeDuration(context.resources.getInteger(R.integer.button_fade_duration))
			setExitFadeDuration(context.resources.getInteger(R.integer.button_fade_duration))
			addState(intArrayOf(android.R.attr.state_focused), shape(R.attr.actionButtonFocusedBackground, R.attr.actionButtonFocusedBorderColor))
			addState(intArrayOf(), shape(R.attr.actionButtonBackground, 0))
		}
		binding.imageButton.foreground = null
		binding.imageButton.imageTintList = ColorStateList(
			arrayOf(
				intArrayOf(android.R.attr.state_focused),
				intArrayOf(android.R.attr.state_activated),
				intArrayOf(),
			),
			intArrayOf(
				LookViews.color(context, R.attr.actionButtonFocusedTextColor, Color.BLACK),
				LookViews.color(context, R.attr.accentColor, Color.WHITE),
				LookViews.color(context, R.attr.actionButtonTextColor, Color.WHITE),
			),
		)

		binding.label.apply {
			isDuplicateParentStateEnabled = true
			alpha = 1f
			setTextColor(ContextCompat.getColorStateList(context, R.color.look_row_text_secondary))
			LookViews.applyBodyFont(this)
		}
	}

	fun setLabel(text: String?) {
		binding.label.isVisible = text != null
		binding.label.text = text
		binding.imageButton.contentDescription = text
	}

	fun setIcon(@DrawableRes resource: Int, maxHeight: Int? = null) {
		binding.imageButton.setImageResource(resource)
		binding.imageButton.maxHeight = maxHeight ?: Int.MAX_VALUE
	}

	fun setPadding(padding: Int?) {
		binding.imageButton.setPadding(padding?.dp(context) ?: 0)
	}

	companion object {
		@JvmStatic
		@Suppress("LongParameterList")
		fun create(
			context: Context,
			@DrawableRes icon: Int,
			maxHeight: Int? = null,
			padding: Int? = null,
			label: String? = null,
			onClickListener: OnClickListener
		) = TextUnderButton(context).apply {
			setLabel(label)
			setIcon(icon, maxHeight)
			setPadding(padding)
			setOnClickListener(onClickListener)
		}
	}
}
