package org.jellyfin.androidtv.ui

import android.graphics.Color
import android.util.TypedValue
import android.widget.TextView
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.databinding.ViewRowDetailsBinding
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.util.dp

/**
 * The top of the details page ([DetailRowView]) in a look: the title in the look's title font, the details and
 * genres in its supporting text colour, the overview without its grey box, in the look's text font. The buttons
 * style themselves (DetailButton), and so does the info row (InfoRowItem). The legacy Classic look doesn't use it.
 */
object DetailsLook {
	@JvmStatic
	fun style(binding: ViewRowDetailsBinding) {
		val context = binding.root.context

		binding.fdTitle.apply {
			setTextColor(LookViews.color(context, R.attr.primaryTextColor, Color.WHITE))
			setTextSize(TypedValue.COMPLEX_UNIT_PX, LookViews.dimension(context, R.attr.detailsTitleTextSize, textSize))
			// Readable over a bright backdrop
			setShadowLayer(8f, 0f, 1f, SHADOW)
			LookViews.applyFont(this, R.attr.detailsTitleFont)
		}

		listOf(binding.infoTitle1, binding.fdGenreRow).forEach { styleInfoText(it) }

		binding.fdSummaryText.apply {
			setBackgroundColor(LookViews.color(context, R.attr.detailsOverviewBackground, Color.TRANSPARENT))
			setTextColor(LookViews.color(context, R.attr.detailsOverviewTextColor, Color.WHITE))
			setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
			setLineSpacing(4.dp(context).toFloat(), 1f)
			LookViews.applyBodyFont(this)
		}
	}

	/**
	 * A line of details (the info lines, the genres, the media details of the info row) in the supporting text
	 * colour and font of the look.
	 */
	@JvmStatic
	fun styleInfoText(view: TextView) {
		view.setTextColor(LookViews.color(view.context, R.attr.secondaryTextColor, Color.WHITE))
		view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
		view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
		LookViews.applyBodyFont(view)
	}

	private const val SHADOW = 0x99000000.toInt()
}
