package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts

/**
 * The colors of the Nocturne look: near black with a purple accent.
 */
internal object NocturneColors {
	val Background = Color(0xFF050507)
	val Surface = Color(0xFF15121C)
	val TextPrimary = Color(0xFFF1EEF8)
	val TextSecondary = Color(0xFFA9A3BB)
	val Synopsis = Color(0xFFD6D1E4)
	val RowTitle = Color(0xFFECE8F6)
	val Accent = Color(0xFF8B5CF6)
	val AccentDeep = Color(0xFF5822B4)
	val Button = Color(0xFF26222F)
	val Inactive = Color(0xFF4B4658)
	val RailIcon = Color(0xFF6F6A80)
	val ChipBorder = Color(0xFF8C86A0)

	/**
	 * The open menu panel.
	 */
	val Panel = Color(0xF2050507)

	/**
	 * Dims the rest of the page behind the open menu.
	 */
	val Scrim = Color(0x6B050507)
}

/**
 * The sizes of the Nocturne look, on the 960x540 dp screen of a TV.
 */
internal object NocturneSizes {
	/**
	 * The closed menu: a slim rail of icons.
	 */
	val RailWidth = 56.dp
	val MenuWidth = 280.dp

	/**
	 * The open menu panel is solid up to here, then fades into the dimmed page.
	 */
	val PanelSolid = 200.dp
	val PanelFade = 380.dp

	/**
	 * How much lower the icons of the closed rail sit than the items of the open menu.
	 */
	val RailDrop = 16.dp
	val MenuItemHeight = 34.dp
	val MenuIconSlot = 40.dp
	val MenuIcon = 18.dp
	val Avatar = 28.dp

	/**
	 * The wordmark at the top left of the hero, level with the avatar in the rail, and the larger one over a message
	 * or while the page loads.
	 */
	val Wordmark = 18.dp
	val WordmarkTop = 29.dp
	val WordmarkLarge = 32.dp

	/**
	 * Where the hero texts and the rows start.
	 */
	val ContentStart = 76.dp

	val HeroHeight = 468.dp
	val BackdropHeight = 460.dp
	val HeroTextTop = 130.dp
	val HeroTextWidth = 420.dp
	val HeroTitle = DpSize(300.dp, 80.dp)
	val ButtonHeight = 36.dp
	val IndicatorTop = 438.dp

	val Tile = DpSize(192.dp, 108.dp)
	val TileGap = 8.dp
	val RowGap = 16.dp

	/**
	 * The name a tile shows at its bottom left when its picture doesn't show the title: a title logo fits in
	 * [TileLogo], half the width and under a third of the height of a tile, and a title in text gets up to
	 * [TileNameWidth].
	 */
	val TileNameInset = 8.dp
	val TileLogo = DpSize(96.dp, 32.dp)
	val TileNameWidth = 136.dp

	/**
	 * Where a row with focus sits, from the top of the screen.
	 */
	val RowTop = 36.dp
}

/**
 * The text styles of the Nocturne look. Inter for everything, Oswald for titles without a logo.
 */
internal object NocturneText {
	val Label = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Medium,
		fontSize = 11.sp,
		letterSpacing = 1.5.sp,
		color = NocturneColors.TextSecondary,
	)
	val Title = TextStyle(
		fontFamily = LookFonts.Oswald,
		fontSize = 40.sp,
		lineHeight = 40.sp,
		color = NocturneColors.TextPrimary,
	)
	val Meta = TextStyle(fontFamily = LookFonts.Inter, fontSize = 12.sp, color = NocturneColors.TextSecondary)
	val Rating = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Medium,
		fontSize = 10.sp,
		color = NocturneColors.TextSecondary,
	)
	val Synopsis = TextStyle(
		fontFamily = LookFonts.Inter,
		fontSize = 13.sp,
		lineHeight = 18.sp,
		color = NocturneColors.Synopsis,
	)
	val Button = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp)
	val RowTitle = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Medium,
		fontSize = 14.sp,
		color = NocturneColors.RowTitle,
	)
	/**
	 * The line under a tile with focus.
	 */
	val TileCaption = TextStyle(fontFamily = LookFonts.Inter, fontSize = 12.sp, color = NocturneColors.TextPrimary)
	val TilePlaceholder = TextStyle(fontFamily = LookFonts.Inter, fontSize = 12.sp, color = NocturneColors.TextSecondary)

	/**
	 * A title on a tile, for items without a logo: the hero title, sized for the tile.
	 */
	val TileName = TextStyle(
		fontFamily = LookFonts.Oswald,
		fontSize = 16.sp,
		lineHeight = 18.sp,
		color = NocturneColors.TextPrimary,
	)

	/**
	 * The season and episode of an episode, like "S2:E5", under its name on the tile.
	 */
	val TileLabel = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Medium,
		fontSize = 10.sp,
		letterSpacing = 0.5.sp,
		color = NocturneColors.TextPrimary,
	)

	val Menu = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 16.sp)
	val Clock = TextStyle(fontFamily = LookFonts.Inter, fontSize = 14.sp, color = NocturneColors.TextSecondary)
	val Message = TextStyle(fontFamily = LookFonts.Inter, fontSize = 16.sp, color = NocturneColors.TextSecondary)
}
