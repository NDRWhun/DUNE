package org.jellyfin.androidtv.ui.browsing.composable.inforow

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.ProvideTextStyle

/**
 * A single item in the [BaseItemInfoRow].
 */
@Composable
fun InfoRowItem(
	// Icon options
	icon: Painter? = null,
	contentDescription: String?,
	// Styling
	colors: Pair<Color, Color> = InfoRowColors.Transparent,
	backgroundCornerRadius: androidx.compose.ui.unit.Dp = 1.dp,
	horizontalPadding: androidx.compose.ui.unit.Dp = 1.dp,
	textSize: androidx.compose.ui.unit.TextUnit = 10.sp,
	// Content
	content: @Composable RowScope.() -> Unit,
) {
	if (JellyfinTheme.look != HomeStyle.CLASSIC) {
		LookInfoRowItem(icon, contentDescription, colors, content)
		return
	}

	val (backgroundColor, foregroundColor) = colors

	val modifier = when {
		backgroundColor.alpha > 0f -> Modifier
			.background(backgroundColor, RoundedCornerShape(backgroundCornerRadius))
			.padding(horizontal = horizontalPadding)

		else -> Modifier
	}

	ProvideTextStyle(
		value = TextStyle(
			color = foregroundColor,
			fontSize = if (backgroundColor.alpha > 0f) textSize else 14.sp,
			fontWeight = FontWeight.SemiBold,
		)
	) {
		Row(
			horizontalArrangement = Arrangement.spacedBy(3.dp),
			verticalAlignment = Alignment.CenterVertically,
			modifier = modifier.fillMaxHeight(),
		) {
			if (icon != null) {
                Image(
                    painter = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(12.dp),
                )
            }

			content()
		}
	}
}

/**
 * [InfoRowItem] in a look: plain values in the look's supporting text colour and font, the labels that had a light
 * box (resolution, codecs, ratings) in an outlined box like the ratings of the look's home screen. The green and red
 * labels (continuing, ended, new) keep their colours.
 */
@Composable
private fun LookInfoRowItem(
	icon: Painter?,
	contentDescription: String?,
	colors: Pair<Color, Color>,
	content: @Composable RowScope.() -> Unit,
) {
	val scheme = JellyfinTheme.colorScheme
	val boxed = colors != InfoRowColors.Transparent
	val outlined = colors == InfoRowColors.Default
	val shape = RoundedCornerShape(3.dp)

	val modifier = when {
		outlined -> Modifier
			.border(1.dp, scheme.onBackgroundSecondary, shape)
			.padding(horizontal = 4.dp)

		boxed -> Modifier
			.background(colors.first, shape)
			.padding(horizontal = 4.dp)

		else -> Modifier
	}

	ProvideTextStyle(
		value = TextStyle(
			color = when {
				outlined || !boxed -> scheme.onBackgroundSecondary
				else -> colors.second
			},
			fontSize = if (boxed) 10.sp else 13.sp,
			fontWeight = if (boxed) FontWeight.Medium else FontWeight.Normal,
		)
	) {
		// Only as high as the text, so the outline hugs it
		Row(
			horizontalArrangement = Arrangement.spacedBy(3.dp),
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.fillMaxHeight(),
		) {
			Row(
				horizontalArrangement = Arrangement.spacedBy(3.dp),
				verticalAlignment = Alignment.CenterVertically,
				modifier = modifier,
			) {
				if (icon != null) {
					Image(
						painter = icon,
						contentDescription = contentDescription,
						modifier = Modifier.size(12.dp),
					)
				}

				content()
			}
		}
	}
}
