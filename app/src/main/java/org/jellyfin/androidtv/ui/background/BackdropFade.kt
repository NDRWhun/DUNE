package org.jellyfin.androidtv.ui.background

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The masks that fade the backdrop into the page, drawn with BlendMode.DstIn. Both ease in and out (smootherstep)
 * instead of ramping linearly: a linear ramp starts and ends with a visible line on a bright picture.
 */
object BackdropFade {
	private const val STEPS = 12

	/**
	 * How wide the fade on the left edge is, in dp, for the backdrop fading intensity setting.
	 */
	fun horizontalSize(intensity: Float): Float = (1.7f - intensity) * 180f

	/**
	 * How far down the picture stays before it has faded out, in dp, for the backdrop fading intensity setting.
	 */
	fun verticalSize(intensity: Float): Float = (1.5f - intensity) * 320f

	/** Transparent at the left edge, opaque from [endX] on. */
	fun leftEdge(endX: Float): Brush = Brush.horizontalGradient(colorStops = stops(fadeIn = true), startX = 0f, endX = endX)

	/** Opaque at the top, transparent from [endY] on. */
	fun bottomEdge(endY: Float): Brush = Brush.verticalGradient(colorStops = stops(fadeIn = false), startY = 0f, endY = endY)

	private fun stops(fadeIn: Boolean): Array<Pair<Float, Color>> = Array(STEPS + 1) { step ->
		val t = step.toFloat() / STEPS
		val eased = t * t * t * (t * (t * 6f - 15f) + 10f)
		t to Color.Black.copy(alpha = if (fadeIn) eased else 1f - eased)
	}
}
