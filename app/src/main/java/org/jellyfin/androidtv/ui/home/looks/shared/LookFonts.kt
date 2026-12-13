package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontWeight
import org.jellyfin.androidtv.R

/**
 * The fonts of the home looks. They are downloadable fonts from the Google Fonts provider (see
 * `res/font`), loaded in the background. Text uses the system sans-serif until a font is ready, and
 * keeps using it when the font can't be loaded (no Google Play services, no network, screenshot tests).
 */
object LookFonts {
	/**
	 * Inter, the UI font of Ember and Nocturne.
	 */
	val Inter = FontFamily(
		Font(R.font.inter_regular, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Async),
		Font(R.font.inter_medium, FontWeight.Medium, loadingStrategy = FontLoadingStrategy.Async),
		Font(R.font.inter_bold, FontWeight.Bold, loadingStrategy = FontLoadingStrategy.Async),
	)

	/**
	 * Nunito Sans, the UI font of Lumina.
	 */
	val NunitoSans = FontFamily(
		Font(R.font.nunito_sans_regular, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Async),
		Font(R.font.nunito_sans_bold, FontWeight.Bold, loadingStrategy = FontLoadingStrategy.Async),
	)

	/**
	 * Oswald, for Nocturne titles of items without a logo.
	 */
	val Oswald = FontFamily(
		Font(R.font.oswald_regular, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Async),
	)

	/**
	 * Bebas Neue, for the Ember Top 10 numerals.
	 */
	val BebasNeue = FontFamily(
		Font(R.font.bebas_neue, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Async),
	)
}
