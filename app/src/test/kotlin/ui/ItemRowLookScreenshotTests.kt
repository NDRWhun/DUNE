package org.jellyfin.androidtv.ui

import android.app.Application
import android.os.Looper
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.theme.ThemedTestActivity
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.util.UUID

/**
 * The track rows of an album or a playlist, in each look and in a theme of the legacy Classic look, saved in
 * app/build/outputs/screenshots/lists: the third row has focus, the second one plays.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class ItemRowLookScreenshotTests {
	private val themes = mapOf(
		"classic" to R.style.Theme_Jellyfin_MutedPurple,
		"ember" to R.style.Theme_Jellyfin_Ember,
		"lumina" to R.style.Theme_Jellyfin_Lumina,
		"nocturne" to R.style.Theme_Jellyfin_Nocturne,
	)

	private val tracks = listOf(
		"Sand and Wind" to 245,
		"The Long Road North" to 312,
		"Water of Life" to 198,
		"Spice Harvest" to 274,
		"Desert Power" to 351,
	)

	@OptIn(ExperimentalRoborazziApi::class)
	@Test
	fun rows() = themes.forEach { (name, theme) ->
		ThemedTestActivity.themeRes = theme
		// Like a TV, out of touch mode, where the rows can't take focus
		InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
		val activity = Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()

		val list = ItemListView(activity)
		tracks.forEachIndexed { index, (title, seconds) ->
			list.addItem(
				BaseItemDto(
					id = UUID.nameUUIDFromBytes(title.toByteArray()),
					type = BaseItemKind.AUDIO,
					name = title,
					artists = listOf("The Fremen Ensemble"),
					runTimeTicks = seconds * 10_000_000L,
				),
				index,
			)
		}
		content.addView(list)
		shadowOf(Looper.getMainLooper()).idle()

		val rows = list.findViewById<LinearLayout>(R.id.songList)
		(rows.getChildAt(1) as ItemRowView).setPlaying(true)
		rows.getChildAt(2).requestFocus()
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
		captureScreenRoboImage("build/outputs/screenshots/lists/rows_$name.png")
	}
}
