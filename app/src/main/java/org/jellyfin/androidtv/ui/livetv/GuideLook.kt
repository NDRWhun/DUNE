package org.jellyfin.androidtv.ui.livetv

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.Spinner
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.databinding.LiveTvGuideBinding
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.base.LookWidgets
import org.jellyfin.androidtv.util.dp

/**
 * The TV guide (live_tv_guide and its cells) in a look: the page in the look's background, programmes and channels as
 * separate tiles in its surface colour, focus in the fill, outline and text colour of its action buttons, and text in
 * its fonts. The legacy Classic look doesn't use it.
 */
object GuideLook {
	/** The gap around a tile, so the grid reads as separate tiles. */
	private const val TILE_GAP_DP = 2

	/** How strongly the colour code of a programme tints its tile. */
	private const val CATEGORY_ALPHA = 0x40

	/** The largest corner of a tile: the guide's tiles are small. */
	private const val TILE_MAX_ROUNDING_DP = 6

	@JvmStatic
	fun style(binding: LiveTvGuideBinding) {
		val context = binding.root.context
		val page = LookViews.color(context, android.R.attr.windowBackground, Color.BLACK)

		listOf(binding.channelScroller, binding.programVScroller, binding.timelineHScroller, binding.displayDate)
			.forEach { it.setBackgroundColor(Color.TRANSPARENT) }
		binding.spinner.setBackgroundColor(page)
		binding.spinner.children.filterIsInstance<TextView>().forEach { LookWidgets.styleText(it, secondary = false) }

		LookWidgets.styleTitle(binding.title, 28f)
		LookWidgets.styleText(binding.summary)
		binding.summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
		binding.summary.setLineSpacing(3.dp(context).toFloat(), 1f)
		styleDate(binding.displayDate)
		listOf(binding.channelsStatus, binding.filterStatus).forEach { LookWidgets.styleText(it) }

		listOf(binding.optionsButton, binding.filterButton, binding.dateButton, binding.resetButton).forEach { button ->
			LookWidgets.styleIconButton(button)
			button.layoutParams = button.layoutParams.apply {
				width = 32.dp(context)
				height = 32.dp(context)
			}
			button.setPadding(6.dp(context), 6.dp(context), 6.dp(context), 6.dp(context))
		}
	}

	/** The colour of the filter status: the main text colour when a filter is on. */
	@JvmStatic
	@ColorInt
	fun statusColor(context: Context, active: Boolean): Int =
		LookViews.color(context, if (active) R.attr.primaryTextColor else R.attr.secondaryTextColor, Color.GRAY)

	/** The date above the channels. */
	private fun styleDate(date: TextView) {
		LookWidgets.styleText(date, secondary = false)
		date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
		LookViews.applyTitleFont(date)
	}

	/** A time on the timeline. */
	@JvmStatic
	fun styleTime(time: TextView) {
		LookWidgets.styleText(time)
		time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
		time.setPadding(TILE_GAP_DP.dp(time.context) + 6.dp(time.context), 0, 0, 0)
	}

	/**
	 * A new programme, channel or paging tile: its text in the look's font, and the tile without focus.
	 */
	@JvmStatic
	fun initTile(tile: ViewGroup, @ColorInt category: Int) {
		tile.allTextViews().filter { it.isPlain() }.forEach { view ->
			LookViews.applyBodyFont(view)
			view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
		}
		styleTile(tile, false, category)
	}

	/**
	 * A programme, channel or paging tile with or without focus. [category] is the colour code of the programme
	 * (0 for none): it tints the tile.
	 */
	@JvmStatic
	fun styleTile(tile: ViewGroup, focused: Boolean, @ColorInt category: Int) {
		tile.background = tileBackground(tile.context, focused, category)
		val text = tileTextColor(tile.context, focused)
		tile.allTextViews().forEach { view ->
			if (view.isPlain()) {
				// The name in the main colour, the rest in the supporting colour; with focus, all in the focus colour
				val main = view.id in mainTextIds
				view.setTextColor(if (focused || main) text else secondaryColor(view.context))
			}
		}
	}

	private fun tileBackground(context: Context, focused: Boolean, @ColorInt category: Int): Drawable {
		val radius = minOf(
			LookViews.dimension(context, R.attr.actionButtonRounding, 0f),
			TILE_MAX_ROUNDING_DP.dp(context).toFloat(),
		)
		val shape = GradientDrawable().apply {
			cornerRadius = radius
			if (focused) {
				setColor(LookViews.color(context, R.attr.actionButtonFocusedBackground, Color.WHITE))
				val border = LookViews.dimension(context, R.attr.actionButtonFocusedBorderWidth, 0f)
				if (border > 0f) setStroke(border.toInt(), LookViews.color(context, R.attr.actionButtonFocusedBorderColor, Color.WHITE))
			} else {
				val surface = LookViews.color(context, R.attr.surfaceBackground, Color.DKGRAY)
				// The colour code over the tile, strong enough to tell the categories apart
				setColor(if (category == 0) surface else ColorUtils.compositeColors(ColorUtils.setAlphaComponent(category, CATEGORY_ALPHA), surface))
			}
		}
		val gap = TILE_GAP_DP.dp(context)
		return InsetDrawable(shape, gap)
	}

	/** The texts of the tiles in the main text colour: the names. */
	private val mainTextIds = setOf(R.id.programName, R.id.channelName, R.id.friendlyName)

	@ColorInt
	private fun tileTextColor(context: Context, focused: Boolean): Int = LookViews.color(
		context,
		if (focused) R.attr.actionButtonFocusedTextColor else R.attr.primaryTextColor,
		Color.WHITE,
	)

	@ColorInt
	private fun secondaryColor(context: Context): Int = LookViews.color(context, R.attr.secondaryTextColor, Color.GRAY)

	/** A text without a fill of its own: not one of the badges (new, HD, rating) of a programme. */
	private fun TextView.isPlain(): Boolean {
		val fill = background
		return fill == null || (fill is ColorDrawable && Color.alpha(fill.color) == 0)
	}

	private fun View.allTextViews(): Sequence<TextView> = when (this) {
		is TextView -> sequenceOf(this)
		is ViewGroup -> children.flatMap { it.allTextViews() }
		else -> emptySequence()
	}

	/**
	 * A popup of the guide (program_detail_popup, new_program_record_popup): a dialog panel of the look, the title
	 * in its title font, text, buttons, choices and check boxes of the look.
	 */
	@JvmStatic
	fun stylePopup(root: ViewGroup) {
		val context = root.context
		root.background = GradientDrawable().apply {
			setColor(LookViews.color(context, R.attr.dialogBackground, Color.BLACK))
			cornerRadius = LookViews.dimension(context, R.attr.dialogRounding, 0f)
			setStroke(1.dp(context), LookViews.color(context, R.attr.dialogBorderColor, Color.TRANSPARENT))
		}
		root.findViewById<TextView>(R.id.title)?.let { LookWidgets.styleTitle(it, 24f) }
		val accent = LookViews.color(context, R.attr.accentColor, Color.WHITE)
		root.allViews().forEach { view ->
			when {
				view.id == R.id.title -> Unit
				view.id == R.id.recordLine -> LookViews.applyBodyFont(view as TextView)
				view is CheckBox -> {
					LookWidgets.styleText(view, secondary = false)
					view.buttonTintList = ColorStateList.valueOf(accent)
				}
				view is Button -> LookWidgets.styleButton(view)
				view is Spinner -> view.background = LookWidgets.actionButtonBackground(context)
				view is TextView -> LookWidgets.styleText(view, secondary = view.id != R.id.summary)
			}
		}
	}

	/**
	 * The line "on channel, date (in ...)" of a popup: the channel in the look's accent colour.
	 */
	@JvmStatic
	fun stylePopupTimeline(row: ViewGroup) {
		row.children.filterIsInstance<TextView>().forEachIndexed { index, text ->
			LookWidgets.styleText(text)
			if (index == 1) text.setTextColor(LookViews.color(text.context, R.attr.accentColor, Color.WHITE))
		}
	}

	/**
	 * The buttons of the programme popup, added for each programme; the favourite button keeps its red heart.
	 */
	@JvmStatic
	fun stylePopupButtons(row: ViewGroup) {
		row.children.forEach { view ->
			when (view) {
				is ImageButton -> styleFavorite(view, view.tag == true)
				is Button -> {
					LookWidgets.styleButton(view)
					// Up to five buttons share the width of the popup: smaller, and without capitals
					view.isAllCaps = false
					view.letterSpacing = 0f
					view.maxLines = 1
					view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
					val padding = 12.dp(view.context)
					view.setPadding(padding, view.paddingTop, padding, view.paddingBottom)
				}
			}
		}
	}

	/**
	 * The favourite button of the programme popup: a round icon button, the heart in the look's colours, red when
	 * the channel is a favourite.
	 */
	@JvmStatic
	fun styleFavorite(button: ImageButton, favorite: Boolean) {
		button.tag = favorite
		LookWidgets.styleIconButton(button)
		val size = 40.dp(button.context)
		button.minimumWidth = size
		button.minimumHeight = size
		val padding = 10.dp(button.context)
		button.setPadding(padding, padding, padding, padding)
		if (favorite) button.imageTintList = null
	}

	private fun View.allViews(): Sequence<View> = when (this) {
		is ViewGroup -> sequenceOf<View>(this) + children.flatMap { it.allViews() }
		else -> sequenceOf(this)
	}
}
