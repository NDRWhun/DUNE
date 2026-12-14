package org.jellyfin.androidtv.ui.itemdetail

import android.app.Application
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.StyleRes
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.model.InfoItem
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.TextUnderButton
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.presentation.MyDetailsOverviewRowPresenter
import org.jellyfin.androidtv.ui.shared.buttons.DetailButton
import org.jellyfin.androidtv.ui.theme.ThemedTestActivity
import org.jellyfin.androidtv.util.MarkdownRenderer
import org.jellyfin.androidtv.util.dp
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID

/**
 * The top of the details page of a movie and of an episode, and the buttons of an album page, in each look and in a
 * theme of the legacy Classic look, saved in app/build/outputs/screenshots/details.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class DetailsLookScreenshotTests {
	private val themes = mapOf(
		"classic" to R.style.Theme_Jellyfin_MutedPurple,
		"ember" to R.style.Theme_Jellyfin_Ember,
		"lumina" to R.style.Theme_Jellyfin_Lumina,
		"nocturne" to R.style.Theme_Jellyfin_Nocturne,
	)

	@Before
	fun startServices() {
		val context = ApplicationProvider.getApplicationContext<Application>()
		startKoin {
			modules(module {
				single { UserPreferences(context) }
				single { ImageLoader(context) }
			})
		}
	}

	@After
	fun stopServices() = stopKoin()

	private fun activity(@StyleRes theme: Int): ThemedTestActivity {
		ThemedTestActivity.themeRes = theme
		// Like a TV, out of touch mode
		InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
		return Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
	}

	@OptIn(ExperimentalRoborazziApi::class)
	private fun capture(name: String) {
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
		captureScreenRoboImage("build/outputs/screenshots/details/$name.png")
	}

	/**
	 * The backdrop at the top right, faded into the page like the app background does.
	 */
	private fun backdrop(content: FrameLayout) {
		val context = content.context
		val page = LookViews.color(context, android.R.attr.windowBackground, 0xFF101010.toInt())
		val picture = ImageView(context).apply {
			setImageDrawable(GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF6B4E2E.toInt(), 0xFFC89B5A.toInt())))
			scaleType = ImageView.ScaleType.FIT_XY
		}
		val fadeLeft = View(context).apply {
			background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(page, 0x00000000))
		}
		val fadeBottom = View(context).apply {
			background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(page, 0x00000000))
		}
		val size = FrameLayout.LayoutParams(650.dp(context), 406.dp(context), Gravity.END or Gravity.TOP)
		content.addView(picture, size)
		content.addView(fadeLeft, FrameLayout.LayoutParams(260.dp(context), 406.dp(context), Gravity.END or Gravity.TOP).apply {
			marginEnd = 390.dp(context)
		})
		content.addView(fadeBottom, FrameLayout.LayoutParams(650.dp(context), 200.dp(context), Gravity.END or Gravity.TOP).apply {
			topMargin = 206.dp(context)
		})
	}

	private fun details(activity: ThemedTestActivity, row: MyDetailsOverviewRow): View {
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()
		backdrop(content)

		val presenter = MyDetailsOverviewRowPresenter(MarkdownRenderer(activity))
		val holder = presenter.onCreateViewHolder(content)
		presenter.onBindViewHolder(holder, row)
		content.addView(holder.view)
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))

		// The picture at the right (a logo or poster): no image loading in the tests
		holder.view.findViewById<ImageView>(R.id.mainImage).setImageDrawable(
			GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF1D3557.toInt(), 0xFF457B9D.toInt()))
				.apply { setSize(320.dp(activity), 180.dp(activity)) },
		)
		return holder.view
	}

	private fun button(activity: ThemedTestActivity, icon: Int, label: String, activated: Boolean = false, progress: Float = 0f) =
		DetailButton.create(activity, icon, label) {}.apply {
			isActivated = activated
			if (progress > 0f) setProgress(progress)
		}

	private val movie = BaseItemDto(
		id = UUID.randomUUID(),
		type = BaseItemKind.MOVIE,
		name = "The Desert Planet",
		productionYear = 2021,
		officialRating = "PG-13",
		communityRating = 7.9f,
		criticRating = 83f,
		runTimeTicks = 155 * 60 * 10_000_000L,
		genres = listOf("Science Fiction", "Adventure", "Drama"),
	)

	private val episode = BaseItemDto(
		id = UUID.randomUUID(),
		type = BaseItemKind.EPISODE,
		name = "The Long Night",
		seriesName = "Sands of Time",
		parentIndexNumber = 2,
		indexNumber = 5,
		premiereDate = LocalDateTime.of(2024, 3, 14, 20, 0),
		officialRating = "TV-14",
		communityRating = 8.4f,
		runTimeTicks = 52 * 60 * 10_000_000L,
		genres = listOf("Drama", "Mystery"),
	)

	private val overview = "A noble family becomes embroiled in a war for control over the galaxy's most valuable " +
		"asset while its heir becomes troubled by visions of a dark future. Far from home, he must learn the ways of " +
		"the desert people to survive."

	@Test
	fun movie() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val resume = button(activity, R.drawable.ic_resume, "Resume from 1:02:13", progress = 0.4f)
		val row = MyDetailsOverviewRow(movie).apply {
			summary = overview
			infoItem1 = InfoItem("Directed by", "Ada Lovelace")
			infoItem2 = InfoItem("Runs", "2h 35m")
			infoItem3 = InfoItem("Ends", "22:41")
			addAction(resume)
			addAction(button(activity, R.drawable.ic_play, "Play from beginning"))
			addAction(button(activity, R.drawable.ic_trailer, "Trailers"))
			addAction(button(activity, R.drawable.ic_watch, "Watched"))
			addAction(button(activity, R.drawable.ic_heart, "Favorite", activated = true))
			addAction(button(activity, R.drawable.ic_more, "More"))
		}
		details(activity, row)
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		// The page focuses its first button before the button shows: move away and back for a focus change
		row.actions[2].requestFocus()
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		resume.requestFocus()
		capture("movie_$name")
	}

	@Test
	fun episode() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val favorite = button(activity, R.drawable.ic_heart, "Favorite", activated = true)
		val row = MyDetailsOverviewRow(episode).apply {
			summary = overview
			infoItem1 = InfoItem("Directed by", "Grace Hopper")
			infoItem2 = InfoItem("Runs", "52m")
			addAction(button(activity, R.drawable.ic_play, "Play"))
			addAction(button(activity, R.drawable.ic_watch, "Watched", activated = true))
			addAction(favorite)
			addAction(button(activity, R.drawable.arrow_back, "Previous episode"))
			addAction(button(activity, R.drawable.go_back, "Go to series"))
			addAction(button(activity, R.drawable.ic_more, "More"))
		}
		details(activity, row)
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		favorite.requestFocus()
		capture("episode_$name")
	}

	@Test
	fun albumButtons() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()
		val size = 35.dp(activity)
		val buttons = android.widget.LinearLayout(activity).apply {
			setPadding(48.dp(activity), 48.dp(activity), 0, 0)
		}
		val play = TextUnderButton.create(activity, R.drawable.ic_play, size, 2, "Play all") {}
		listOf(
			play,
			TextUnderButton.create(activity, R.drawable.ic_shuffle, size, 2, "Shuffle") {},
			TextUnderButton.create(activity, R.drawable.ic_mix, size, 2, "Instant mix") {},
			TextUnderButton.create(activity, R.drawable.ic_heart, size, 2, "Favorite") {}.apply { isActivated = true },
			TextUnderButton.create(activity, R.drawable.ic_user, size, 4, "Artist") {},
		).forEach { buttons.addView(it) }
		content.addView(buttons)
		play.requestFocus()
		capture("album_buttons_$name")
	}
}
