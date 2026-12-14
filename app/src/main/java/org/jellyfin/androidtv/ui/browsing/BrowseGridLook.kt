package org.jellyfin.androidtv.ui.browsing

import android.graphics.Color
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.util.dp

/**
 * The library grid ([BrowseGridFragment]) in a look: its header and toolbar in the colours and fonts of the look.
 * The legacy Classic look doesn't use it.
 */
object BrowseGridLook {
	private const val SHADOW_COLOR = 0xB3000000.toInt()
	private const val SHADOW_RADIUS = 6f
	private const val SHADOW_DY = 1f

	/**
	 * A toolbar button: one pill that is filled in the focus colour of the look while it has focus, with its label
	 * in the look's font. The icon follows the pill, or shows the accent colour while its filter is on.
	 */
	@JvmStatic
	fun styleToolbarButton(container: LinearLayout, icon: ImageButton, label: TextView) {
		val context = container.context
		val colors = ContextCompat.getColorStateList(context, R.color.look_button_text)
		container.setPadding(10.dp(context), 4.dp(context), 12.dp(context), 4.dp(context))
		container.setBackgroundResource(R.drawable.look_button_focus)
		container.setOnFocusChangeListener { _, hasFocus ->
			icon.isSelected = hasFocus
			label.isSelected = hasFocus
		}
		// The pill takes focus, not the icon in it
		icon.isFocusable = false
		icon.background = null
		icon.foreground = null
		icon.imageTintList = colors
		label.setTextColor(colors)
		label.textSize = 13f
		LookViews.applyBodyFont(label)
	}

	/**
	 * The title, length, year and ratings of the focused item over the grid, and the counter and status at the
	 * bottom: plain text in the look's colours and fonts, with a soft shadow to stay readable over a backdrop.
	 */
	@JvmStatic
	fun styleHeader(root: View) {
		val context = root.context
		val primary = LookViews.color(context, R.attr.primaryTextColor, Color.WHITE)
		val secondary = LookViews.color(context, R.attr.secondaryTextColor, Color.LTGRAY)

		root.findViewById<View>(R.id.itemTitleContainer).background = null
		root.findViewById<TextView>(R.id.itemTitle).apply {
			setTextColor(primary)
			setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DY, SHADOW_COLOR)
			LookViews.applyTitleFont(this)
		}
		listOf(R.id.yearRatingSeparator, R.id.communityRating, R.id.ratingSeparator, R.id.criticRating).forEach { id ->
			root.findViewById<TextView>(id).apply {
				setTextColor(secondary)
				setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DY, SHADOW_COLOR)
				LookViews.applyBodyFont(this)
			}
		}
		listOf(R.id.counter, R.id.statusText).forEach { id ->
			root.findViewById<TextView>(id).apply {
				setTextColor(secondary)
				alpha = 1f
				LookViews.applyBodyFont(this)
			}
		}
	}
}
