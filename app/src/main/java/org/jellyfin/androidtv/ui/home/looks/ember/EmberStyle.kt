package org.jellyfin.androidtv.ui.home.looks.ember

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts

/**
 * The colors of the Ember look.
 */
internal object EmberColors {
	val Background = Color(0xFF000000)
	val Placeholder = Color(0xFF2A2A2E)
	val TextPrimary = Color(0xFFFFFFFF)
	val TextSecondary = Color(0xFFB3B3B3)
	val Meta = Color(0xFFBCBCBC)
	val Synopsis = Color(0xFFE5E5E5)
	val Accent = Color(0xFFE50914)
	val ProgressTrack = Color(0xFF5A5A5A)
	val MenuPill = Color(0xFF3A3A3D)
	val Chip = Color(0xB3000000)
	val NumeralOutline = Color(0xFF6F6F73)

	/**
	 * The bottom of an expanded tile, behind the logo or title it adds to its picture.
	 */
	val TileScrim = Color(0x8C000000)
}

/**
 * Sizes of the Ember look, on the 960x540 dp screen of a TV.
 */
internal object EmberDimens {
	/**
	 * Left margin of the avatar, row titles, tiles and details, and right margin of the clock.
	 */
	val Margin = 48.dp

	val MenuTop = 16.dp
	val MenuHeight = 48.dp
	val MenuPillHeight = 32.dp
	val MenuPillPadding = 10.dp

	/**
	 * With the padding of the pills, this leaves 24 dp between two menu labels.
	 */
	val MenuSpacing = 4.dp
	val MenuIconSize = 18.dp
	val AvatarSize = 28.dp
	val AvatarRadius = 4.dp

	/**
	 * The top of the My page: the avatar, and next to it the user's name over the buttons. The buttons start
	 * where the tiles of a row do, and the title of the row under them starts 172 dp down the screen.
	 */
	val ProfileHeight = 96.dp
	val ProfileAvatarSize = 64.dp
	val ProfileAvatarRadius = 6.dp
	val ProfileGap = 16.dp
	val ProfileButtonGap = 12.dp

	/**
	 * The rows start under the menu: the rows above the focused one scroll away behind this line.
	 */
	val ContentTop = 64.dp

	/**
	 * The focused row's title sits at y 76 dp.
	 */
	val RowTitleTop = 12.dp

	/**
	 * The tiles start at y 108 dp.
	 */
	val RowTitleHeight = 32.dp

	/**
	 * Every row takes this much room, so the next row's title shows at y 410 dp.
	 */
	val RowHeight = 334.dp

	/**
	 * Room under the last row, so it can scroll up into the focused row's place too.
	 */
	val ListBottom = 140.dp

	val TileHeight = 196.dp
	val PosterWidth = 131.dp
	val ExpandedWidth = 348.dp
	val TileGap = 8.dp
	val TileRadius = 6.dp

	/**
	 * Room after the last tile of a row, so the last tile can scroll to the left too. It is enough for a poster
	 * that hasn't grown yet (more than the 960 dp screen less the margin and a poster): a row can't scroll past
	 * its content, and would stop short of the margin while the focused tile grows.
	 */
	val RowEnd = 800.dp

	val PosterSize = DpSize(PosterWidth, TileHeight)
	val ExpandedSize = DpSize(ExpandedWidth, TileHeight)

	/**
	 * The logo of an expanded tile takes at most 45% of its width and 35% of its height.
	 */
	val LogoSize = DpSize(ExpandedWidth * LOGO_WIDTH, TileHeight * LOGO_HEIGHT)
	val LogoInset = 16.dp
	val BadgeInset = 8.dp
	val ProgressHeight = 3.dp

	/**
	 * The details under the focused row sit at y 312 dp.
	 */
	val DetailsGap = 8.dp
	val DetailsWidth = 420.dp

	/**
	 * Boxes of the Top 10 ranks. Each rank shows whole, [NumeralGap] before its poster.
	 */
	val NumeralWidth = 100.dp
	val NumeralWideWidth = 168.dp
	val NumeralGap = 4.dp
}

private const val LOGO_WIDTH = 0.45f
private const val LOGO_HEIGHT = 0.35f

/**
 * Tiles grow, shrink and fade between poster and backdrop in 250 ms.
 */
internal const val EMBER_EXPAND_MILLIS = 250

/**
 * Focus outlines and menu pills change in 150 ms.
 */
internal const val EMBER_FOCUS_MILLIS = 150

internal val EmberTileShape = RoundedCornerShape(EmberDimens.TileRadius)

/**
 * The text styles of the look. Inter loads in the background; until then, and in screenshot tests, text uses
 * the system sans-serif.
 */
internal object EmberText {
	val Menu = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp)
	val Clock = TextStyle(fontFamily = LookFonts.Inter, fontSize = 14.sp, color = EmberColors.TextSecondary)
	val RowTitle = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = EmberColors.TextPrimary)
	val ProfileName = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = EmberColors.TextPrimary)
	val Meta = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = EmberColors.Meta)
	val Synopsis = TextStyle(fontFamily = LookFonts.Inter, fontSize = 14.sp, lineHeight = 20.sp, color = EmberColors.Synopsis)
	val TileTitle = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = EmberColors.TextPrimary)
	val PosterTitle = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Medium,
		fontSize = 14.sp,
		color = EmberColors.TextSecondary,
		textAlign = TextAlign.Center,
	)
	val Badge = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = EmberColors.TextPrimary)
	val Message = TextStyle(fontFamily = LookFonts.Inter, fontSize = 16.sp, color = EmberColors.TextSecondary)
}

private val OutlineWidth = 2.dp
private val OutlineGap = 3.dp

/**
 * Draws the focus outline around this element: 2 dp of white, 3 dp away from it.
 *
 * @param radius the corner radius of the element
 */
internal fun DrawScope.drawEmberOutline(alpha: Float, radius: Dp) {
	if (alpha <= 0f) return

	val stroke = OutlineWidth.toPx()
	// The stroke is centered on the outline
	val inset = OutlineGap.toPx() + stroke / 2
	drawRoundRect(
		color = EmberColors.TextPrimary,
		topLeft = Offset(-inset, -inset),
		size = Size(size.width + inset * 2, size.height + inset * 2),
		cornerRadius = CornerRadius(radius.toPx() + inset),
		alpha = alpha,
		style = Stroke(width = stroke),
	)
}

private val ClickKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * Makes an element focusable and clickable with the OK button of a remote (or Enter on a keyboard). It clicks
 * when the button is released, like the other TV components.
 */
internal fun Modifier.emberClickable(action: () -> Unit): Modifier = this
	.semantics {
		role = Role.Button
		onClick {
			action()
			true
		}
	}
	.then(EmberClickElement(action))
	.focusable()

private data class EmberClickElement(val action: () -> Unit) : ModifierNodeElement<EmberClickNode>() {
	override fun create() = EmberClickNode(action)

	override fun update(node: EmberClickNode) {
		node.action = action
	}

	override fun InspectorInfo.inspectableProperties() {
		name = "emberClickable"
	}
}

private class EmberClickNode(var action: () -> Unit) : Modifier.Node(), KeyInputModifierNode {
	/**
	 * Only a press that started on this element clicks it, not the release of a press that moved focus here.
	 */
	private var pressed = false

	override fun onKeyEvent(event: KeyEvent): Boolean {
		if (event.key !in ClickKeys) return false

		when (event.type) {
			KeyEventType.KeyDown -> pressed = true
			KeyEventType.KeyUp -> if (pressed) {
				pressed = false
				action()
			}
		}
		return true
	}

	override fun onPreKeyEvent(event: KeyEvent) = false
}

/**
 * Scrolls a list so that the focused element's leading edge stays [pivot] pixels from the start of the list:
 * this keeps the focused tile at the left of its row, and the focused row right under the menu.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class EmberPivot(private val pivot: Float) : BringIntoViewSpec {
	override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - pivot
}

/**
 * Doesn't scroll to bring the focused tile into view: the row scrolls to it by itself (see EmberTileRow).
 */
@OptIn(ExperimentalFoundationApi::class)
internal object EmberNoScroll : BringIntoViewSpec {
	override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}
