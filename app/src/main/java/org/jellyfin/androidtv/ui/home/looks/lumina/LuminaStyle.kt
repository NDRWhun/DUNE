@file:OptIn(ExperimentalFoundationApi::class)

package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts

/**
 * The colors of the Lumina look. Focus is always white: a white fill with background-colored text, or a white
 * border.
 */
internal object LuminaColors {
	val Background = Color(0xFF0B0E1A)
	val Surface = Color(0xFF151B2E)

	/**
	 * The see-through pill behind the tabs: dark enough to keep the tab names readable over any backdrop, even a
	 * white one, and a little lighter than the background, so it still shows over a dark one.
	 */
	val TabContainer = Color(0xCC202536)
	val TextPrimary = Color(0xFFFFFFFF)
	val TextSecondary = Color(0xFFCAD2E6)
	val SmallLabel = Color(0xFFAEBBE0)
	val RailIcon = Color(0xFF8E9BC0)
	val InactiveDot = Color(0xFF56607F)
	val Overview = Color(0xFFDFE6F7)
	val Button = Color(0x26FFFFFF)
	val ProgressTrack = Color(0x4DFFFFFF)
	val TileShadow = Color(0xB3000000)
}

/**
 * Sizes and positions on the 960x540 dp TV screen.
 */
internal object LuminaSizes {
	val HeroHeight = 440.dp
	val HeroImage = DpSize(960.dp, 440.dp)

	/**
	 * The height of the top of the page when there is no hero: just the tabs.
	 */
	val TabsOnlyHeight = 84.dp
	val TabsTop = 20.dp
	// The dark fade over the top of the hero, behind the tabs and the clock
	val HeroTopFadeHeight = 160.dp

	/**
	 * The wordmark at the top left. Its picture is taller than its letters, for the glow: this lines the letters up
	 * with the tabs.
	 */
	val Wordmark = 34.dp
	val WordmarkTop = 25.dp

	/**
	 * Where the hero texts and the rows start.
	 */
	val ContentStart = 88.dp
	val ContentEnd = 48.dp

	/**
	 * The hero texts take at most the space from [HeroTextTop] down to the bottom of the buttons. They grow
	 * upwards from the buttons, and a long title or a tall logo leaves less room for the logo.
	 */
	val HeroTextTop = 140.dp
	val HeroButtonsBottom = 388.dp
	val HeroTextWidth = 400.dp
	val Logo = DpSize(360.dp, 120.dp)
	val Button = 40.dp
	val DotsCenter = 428.dp
	val Dot = 6.dp

	val Tile = DpSize(220.dp, 124.dp)
	val TileGap = 12.dp

	/**
	 * The name the look draws on a tile whose picture doesn't show it stays in the lower third of the tile. It
	 * starts where the progress bar starts, and ends [TileNameBottom] above the bottom edge, or
	 * [TileNameAboveProgress] above it when the tile has a progress bar.
	 */
	val TileNameArea = Tile.height / 3
	val TileNameStart = 10.dp
	val TileNameBottom = 8.dp
	val TileNameAboveProgress = 17.dp
	val TileLogoWidth = 120.dp
	val TileLabelGap = 6.dp

	/**
	 * Where the title of a focused row sits, from the top of the screen.
	 */
	val FocusedRowTop = 52.dp

	val Rail = 64.dp
	val RailOpen = 240.dp
	val RailItem = 40.dp
	val RailIcon = 20.dp
	val Avatar = 32.dp
}

internal object LuminaShapes {
	val Button = RoundedCornerShape(6.dp)
	val Tile = RoundedCornerShape(6.dp)
	val Chip = RoundedCornerShape(3.dp)
}

/**
 * The text styles of the look, all in Nunito Sans. Styles without a color take the color of the button or
 * surface they are on.
 */
internal object LuminaText {
	private val Font = LookFonts.NunitoSans

	val Tab = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 14.sp)
	val Label = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 12.sp,
		color = LuminaColors.SmallLabel,
	)
	val HeroTitle = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 36.sp,
		lineHeight = 40.sp,
		color = LuminaColors.TextPrimary,
	)
	val Status = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 14.sp,
		color = LuminaColors.TextPrimary,
	)
	val Meta = TextStyle(fontFamily = Font, fontSize = 12.sp, color = LuminaColors.TextSecondary)
	val Chip = TextStyle(fontFamily = Font, fontSize = 11.sp, color = LuminaColors.TextSecondary)
	val Overview = TextStyle(
		fontFamily = Font,
		fontSize = 13.sp,
		lineHeight = 18.sp,
		color = LuminaColors.Overview,
	)
	val Button = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 13.sp,
		letterSpacing = 1.sp,
	)
	val RowTitle = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 15.sp,
		color = LuminaColors.TextPrimary,
	)
	val TileTitle = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 14.sp,
		lineHeight = 16.sp,
		color = LuminaColors.TextPrimary,
	)

	/**
	 * The short label of an episode on its tile, like "S2:E5".
	 */
	val TileLabel = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 11.sp,
		color = LuminaColors.TextSecondary,
	)

	val Badge = TextStyle(
		fontFamily = Font,
		fontWeight = FontWeight.Bold,
		fontSize = 10.sp,
		color = LuminaColors.Background,
	)
	val Rail = TextStyle(fontFamily = Font, fontSize = 16.sp)

	/**
	 * The clock at the top right, in white with a soft shadow, over the dark fade at the top of the hero, to stay
	 * readable over a bright backdrop.
	 */
	val Clock = TextStyle(
		fontFamily = Font,
		fontSize = 14.sp,
		color = LuminaColors.TextPrimary,
		shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), offset = Offset(0f, 1f), blurRadius = 6f),
	)
	val Message = TextStyle(fontFamily = Font, fontSize = 16.sp, color = LuminaColors.TextSecondary)
}

internal object LuminaBrushes {
	/**
	 * Darkens the left of the hero behind the texts and the rail.
	 */
	val HeroLeft = Brush.horizontalGradient(
		0f to LuminaColors.Background,
		0.2f to LuminaColors.Background.copy(alpha = 0.85f),
		0.55f to Color.Transparent,
	)

	/**
	 * Darkens the top of the hero a little, behind the tabs and the clock, so the clock stays readable over a bright
	 * backdrop.
	 */
	val HeroTop = Brush.verticalGradient(
		0f to LuminaColors.Background.copy(alpha = 0.7f),
		0.35f to LuminaColors.Background.copy(alpha = 0.45f),
		1f to Color.Transparent,
	)

	/**
	 * Fades the bottom of the hero out into the background picture behind the rows. A mask: only its alpha counts.
	 */
	val HeroBottom = Brush.verticalGradient(
		0.55f to Color.Black,
		1f to Color.Transparent,
	)

	/**
	 * Over the top of the page once the hero scrolled away, where the row above the focused one ends. The background
	 * picture is plain there, in the background colour, so the fade blends into it.
	 */
	val TopFade = Brush.verticalGradient(
		0f to LuminaColors.Background,
		1f to Color.Transparent,
	)

	/**
	 * Behind the opened rail: solid under its labels (the open rail is 240 dp, 25% of the screen) and over almost
	 * all of the hero texts, which end at about half the screen, so they don't show through next to the rail. It
	 * then fades out over the rest of the page.
	 */
	val RailScrim = Brush.horizontalGradient(
		0f to LuminaColors.Background,
		0.45f to LuminaColors.Background,
		0.6f to LuminaColors.Background.copy(alpha = 0.9f),
		0.8f to LuminaColors.Background.copy(alpha = 0.5f),
		1f to Color.Transparent,
	)

	/**
	 * Behind the name the look draws on a tile: a soft fade to dark over the lower half of the tile.
	 */
	val TileFade = Brush.verticalGradient(
		0f to Color.Transparent,
		0.4f to LuminaColors.Background.copy(alpha = 0.3f),
		1f to LuminaColors.Background.copy(alpha = 0.85f),
	)
}

/**
 * Keeps the page still when focus moves: the look scrolls the page itself, so the hero and the focused row
 * always end up in the same place, whatever the TV's default scrolling is.
 */
internal object LuminaPageScrollSpec : BringIntoViewSpec {
	override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/**
 * Scrolls a row just enough to show the focused tile between the margins of the row ([start] and [end], in
 * pixels).
 */
internal class LuminaRowScrollSpec(
	private val start: Float,
	private val end: Float,
) : BringIntoViewSpec {
	override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
		val beforeStart = offset - start
		val afterEnd = offset + size - (containerSize - end)
		return when {
			beforeStart < 0f -> beforeStart
			afterEnd > 0f -> minOf(afterEnd, beforeStart)
			else -> 0f
		}
	}
}
