package org.jellyfin.androidtv.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.util.dp
import kotlin.math.min

/**
 * A row of the album and playlist lists ([ItemRowView]) in a look: the row with focus is lifted like the look's cards
 * (a surface with the card's corners, its outline or its accent bar), the text is in the look's colours and font.
 * The legacy Classic look doesn't use it.
 */
object ItemRowLook {
	@JvmStatic
	fun style(row: View, title: TextView, others: List<TextView>) {
		val context = row.context
		row.background = background(row)

		title.setTextColor(LookViews.color(context, R.attr.primaryTextColor, Color.WHITE))
		LookViews.applyBodyFont(title)
		val secondary = ContextCompat.getColorStateList(context, R.color.look_row_text_secondary)
		others.forEach {
			it.setTextColor(secondary)
			LookViews.applyBodyFont(it)
		}
	}

	/**
	 * The play mark on [index] of the track that plays, in the look's accent colour.
	 */
	@JvmStatic
	fun stylePlaying(index: TextView, playing: Boolean) {
		index.backgroundTintList = if (playing) {
			ColorStateList.valueOf(LookViews.color(index.context, R.attr.accentColor, Color.WHITE))
		} else null
	}

	private fun background(row: View): Drawable {
		val context = row.context
		val radius = LookViews.dimension(context, R.attr.cardImageRounding, 0f)
		// Thinner than on the cards: a row is long and low
		val border = min(LookViews.dimension(context, R.attr.cardFocusBorderWidth, 0f), 2.dp(context).toFloat())
		val bar = LookViews.getBoolean(context, R.attr.cardFocusBar, false)

		val surface = GradientDrawable().apply {
			setColor(LookViews.color(context, R.attr.surfaceElevatedBackground, Color.DKGRAY))
			cornerRadius = radius
			if (border > 0f) setStroke(border.toInt(), LookViews.color(context, R.attr.focusBorderColor, Color.WHITE))
		}
		val focused = if (bar) {
			val accent = GradientDrawable().apply {
				setColor(LookViews.color(context, R.attr.accentColor, Color.WHITE))
				cornerRadius = radius
			}
			LayerDrawable(arrayOf(surface, accent)).apply {
				setLayerGravity(1, Gravity.START or Gravity.FILL_VERTICAL)
				setLayerWidth(1, 3.dp(context))
			}
		} else surface

		return StateListDrawable().apply {
			setEnterFadeDuration(context.resources.getInteger(R.integer.button_fade_duration))
			setExitFadeDuration(context.resources.getInteger(R.integer.button_fade_duration))
			addState(intArrayOf(android.R.attr.state_selected), focused)
			addState(intArrayOf(android.R.attr.state_focused), focused)
			addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
		}
	}
}
