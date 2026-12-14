package org.jellyfin.androidtv.ui.shared.buttons

import android.content.Context
import android.graphics.Color.WHITE
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.base.lookFontFamily

/**
 * The action buttons of a page ([DetailButton]) in a look, from the actionButton* attributes of its theme (attrs.xml).
 */
data class DetailButtonLook(
	val background: Color,
	val content: Color,
	val focusedBackground: Color,
	val focusedContent: Color,
	val focusedBorder: Color,
	val focusedBorderWidth: Dp,
	val rounding: Dp,
	val accent: Color,
	val progress: Color,
	val allCaps: Boolean,
	val labelsOnFocus: Boolean,
	val font: FontFamily?,
	val fontWeight: FontWeight,
	val letterSpacing: TextUnit,
) {
	companion object {
		/**
		 * The buttons of the look of [context]'s theme, or null in the legacy Classic look.
		 */
		fun of(context: Context): DetailButtonLook? {
			val look = LookViews.look(context)
			if (look == HomeStyle.CLASSIC) return null

			val density = context.resources.displayMetrics.density
			fun color(attr: Int) = Color(LookViews.color(context, attr, WHITE))
			fun dp(attr: Int) = (LookViews.dimension(context, attr, 0f) / density).dp

			return DetailButtonLook(
				background = color(R.attr.actionButtonBackground),
				content = color(R.attr.actionButtonTextColor),
				focusedBackground = color(R.attr.actionButtonFocusedBackground),
				focusedContent = color(R.attr.actionButtonFocusedTextColor),
				focusedBorder = color(R.attr.actionButtonFocusedBorderColor),
				focusedBorderWidth = dp(R.attr.actionButtonFocusedBorderWidth),
				rounding = dp(R.attr.actionButtonRounding),
				accent = color(R.attr.accentColor),
				progress = color(R.attr.progressPrimary),
				allCaps = LookViews.getBoolean(context, R.attr.actionButtonAllCaps, false),
				labelsOnFocus = LookViews.enumValue(context, R.attr.actionButtonLabels, 0) == 1,
				font = lookFontFamily(look),
				fontWeight = if (look == HomeStyle.LUMINA) FontWeight.Bold else FontWeight.Medium,
				letterSpacing = if (look == HomeStyle.LUMINA) 1.sp else TextUnit.Unspecified,
			)
		}
	}
}
