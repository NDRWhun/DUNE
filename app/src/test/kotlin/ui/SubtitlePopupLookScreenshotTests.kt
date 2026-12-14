package org.jellyfin.androidtv.ui

import android.app.Application
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.base.LookWidgets
import org.jellyfin.androidtv.ui.theme.ThemedTestActivity
import org.jellyfin.androidtv.util.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/**
 * The subtitle download popup (subtitle_management_popup) in each look and in a theme of the legacy Classic look,
 * saved in app/build/outputs/screenshots/overlays: its layout with a few subtitles, styled like the popup does it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class SubtitlePopupLookScreenshotTests {
	private val themes = mapOf(
		"classic" to R.style.Theme_Jellyfin_MutedPurple,
		"ember" to R.style.Theme_Jellyfin_Ember,
		"lumina" to R.style.Theme_Jellyfin_Lumina,
		"nocturne" to R.style.Theme_Jellyfin_Nocturne,
	)

	@OptIn(ExperimentalRoborazziApi::class)
	@Test
	fun subtitles() = themes.forEach { (name, theme) ->
		ThemedTestActivity.themeRes = theme
		InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
		val activity = Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()
		// A frame of the film behind the popup
		content.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF3D2C1E.toInt(), 0xFF1D3557.toInt()))

		val popup = LayoutInflater.from(activity).inflate(R.layout.subtitle_management_popup, content, false) as ViewGroup
		content.addView(popup, FrameLayout.LayoutParams(900.dp(activity) / 2 * 2, 470.dp(activity)).apply {
			leftMargin = 30.dp(activity)
			topMargin = 35.dp(activity)
		})
		if (LookViews.isLook(activity)) LookWidgets.stylePopup(popup)

		popup.findViewById<ListView>(R.id.current_subtitles_list).adapter =
			ArrayAdapter(activity, android.R.layout.simple_list_item_1, listOf("English (SRT)", "French - Forced (ASS)"))
		popup.findViewById<Spinner>(R.id.language_spinner).adapter =
			ArrayAdapter(activity, android.R.layout.simple_spinner_item, listOf("English", "Spanish"))
		popup.findViewById<TextView>(R.id.available_subtitles_label).text = activity.getString(R.string.subtitle_management_available_count, 2)
		popup.findViewById<ListView>(R.id.available_subtitles_list).adapter =
			ArrayAdapter(activity, android.R.layout.simple_list_item_1, listOf("Movie.2026.1080p.en.srt", "Movie.2026.WEB.en.hi.srt"))
		popup.findViewById<ProgressBar>(R.id.progress_bar).visibility = android.view.View.GONE

		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		val search = popup.findViewById<Button>(R.id.search_button)
		search.isFocusableInTouchMode = true
		search.requestFocus()
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
		activity.window.decorView.jumpDrawablesToCurrentState()
		captureScreenRoboImage("build/outputs/screenshots/overlays/subtitles_$name.png")
	}
}
