package org.jellyfin.androidtv.ui.browsing

import android.app.Application
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StyleRes
import androidx.core.view.children
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.VerticalAlphaPickerView
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.card.LegacyImageCardView
import org.jellyfin.androidtv.ui.presentation.PositionableListRowPresenter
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
 * The cards and row titles of the browse screens, and the header, toolbar and letters of the library grid, in each
 * look and in a theme of the legacy Classic look, saved in app/build/outputs/screenshots/browse.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class BrowseLookScreenshotTests {
	private val themes = mapOf(
		"classic" to R.style.Theme_Jellyfin_MutedPurple,
		"ember" to R.style.Theme_Jellyfin_Ember,
		"lumina" to R.style.Theme_Jellyfin_Lumina,
		"nocturne" to R.style.Theme_Jellyfin_Nocturne,
	)

	private val palettes = listOf(
		0xFF1B2A49 to 0xFF5B3A8C,
		0xFF0F3D3E to 0xFF2E8B57,
		0xFF4A1C1C to 0xFFC0392B,
		0xFF1D3557 to 0xFF457B9D,
		0xFF3D2C1E to 0xFFD4A373,
		0xFF2B193D to 0xFFE07A5F,
		0xFF0B3C5D to 0xFF328CC1,
		0xFF2D3A3A to 0xFF8AA29E,
	)

	private val movies = listOf("Arrival", "Blade Runner", "Dune", "Heat", "Inception", "Jaws", "Moon", "Up")

	private fun activity(@StyleRes theme: Int): ThemedTestActivity {
		ThemedTestActivity.themeRes = theme
		return Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
	}

	@OptIn(ExperimentalRoborazziApi::class)
	private fun capture(name: String) {
		// Long enough for the focus animations of the cards
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
		captureScreenRoboImage("build/outputs/screenshots/browse/$name.png")
	}

	private fun picture(index: Int) = GradientDrawable(
		GradientDrawable.Orientation.TL_BR,
		palettes[index % palettes.size].let { (from, to) -> intArrayOf(from.toInt(), to.toInt()) },
	)

	private fun card(
		context: Context,
		index: Int,
		title: String,
		width: Int,
		height: Int,
		subtitle: String? = null,
		unwatched: Int = -1,
		progress: Int = 0,
		favorite: Boolean = false,
	) = LegacyImageCardView(context, true).apply {
		// Like CardPresenter
		setBackgroundColor(LookViews.color(context, R.attr.cardViewBackground, Color.TRANSPARENT))
		setMainImageDimensions(width, height)
		mainImageView.setImageDrawable(picture(index))
		setTitleText(title)
		setContentText(subtitle.orEmpty())
		setUnwatchedCount(unwatched)
		setProgress(progress)
		showFavIcon(favorite)
	}

	/**
	 * A row title like the browse screens show it, from the header presenter of their rows.
	 */
	private fun rowHeader(parent: ViewGroup, title: String): View {
		val presenter = PositionableListRowPresenter().headerPresenter
		val holder = presenter.onCreateViewHolder(parent)
		presenter.onBindViewHolder(holder, ListRow(HeaderItem(title), ArrayObjectAdapter()))
		return holder.view
	}

	private fun row(context: Context, cards: List<View>) = LinearLayout(context).apply {
		orientation = LinearLayout.HORIZONTAL
		clipChildren = false
		clipToPadding = false
		setPadding(0, 6.dp(context), 0, 6.dp(context))
		cards.forEach { card ->
			addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
				marginEnd = 16.dp(context)
			})
		}
	}

	private fun View.focus() {
		isFocusableInTouchMode = true
		requestFocus()
	}

	@Test
	fun cardRows() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()

		val episodes = listOf("Pilot", "The Long Night", "Homecoming", "Aftermath").mapIndexed { index, title ->
			card(activity, index + 3, title, 213, 120, subtitle = "S1:E${index + 1}", progress = if (index == 0) 40 else 0)
		}
		val posters = movies.take(7).mapIndexed { index, title ->
			card(
				activity, index, title, 100, 150,
				subtitle = listOf("2016", "1982", "2021", "1995", "2010", "1975", "2009")[index],
				unwatched = if (index == 2) 3 else if (index == 4) 0 else -1,
				favorite = index == 1,
			)
		}

		val page = LinearLayout(activity).apply {
			orientation = LinearLayout.VERTICAL
			clipChildren = false
			clipToPadding = false
			setPadding(48.dp(activity), 24.dp(activity), 0, 0)
		}
		page.addView(rowHeader(page, "Continue watching"))
		page.addView(row(activity, episodes))
		page.addView(rowHeader(page, "Movies"))
		page.addView(row(activity, posters))
		content.addView(page)
		// The rows of the browse screens are expanded: their cards are activated, which shows their info
		page.isActivated = true

		posters[1].requestFocus()
		capture("cards_$name")
	}

	/**
	 * The library grid page, without its clock and now playing button (they need the app's services).
	 */
	private fun gridPage(activity: ThemedTestActivity): View {
		val inflater = LayoutInflater.from(activity).cloneInContext(activity)
		inflater.factory2 = object : LayoutInflater.Factory2 {
			override fun onCreateView(parent: View?, name: String, context: Context, attrs: AttributeSet): View? =
				if (name.endsWith("ClockUserView") || name.endsWith("NowPlayingView")) View(context, attrs) else null

			override fun onCreateView(name: String, context: Context, attrs: AttributeSet): View? =
				onCreateView(null, name, context, attrs)
		}
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()
		val root = inflater.inflate(R.layout.horizontal_grid_browse, content, false)
		content.addView(root)

		// The toolbar, with the unwatched filter on
		val toolBar = root.findViewById<LinearLayout>(R.id.toolBar)
		val size = 27.dp(activity)
		BrowseGridFragment.createToolbarButton(toolBar, R.drawable.ic_sort, "Sort by", "Sort by", size) {}
		BrowseGridFragment.createToolbarButton(toolBar, R.drawable.ic_masks, "Genres", "Genres", size) {}
		BrowseGridFragment.createToolbarButton(toolBar, R.drawable.ic_unwatch, "Unwatched", "Watched", size) {}.isActivated = true
		BrowseGridFragment.createToolbarButton(toolBar, R.drawable.ic_heart, "Favorite", "Favorites", size) {}
		BrowseGridFragment.createToolbarButton(toolBar, R.drawable.ic_settings, "Settings", "Settings", size) {}

		// The letters at the side
		val sidebar = root.findViewById<ViewGroup>(R.id.alphabetSidebar).getChildAt(0) as LinearLayout
		sidebar.addView(VerticalAlphaPickerView(activity))

		// The focused item over the grid
		root.findViewById<View>(R.id.itemTitleContainer).visibility = View.VISIBLE
		root.findViewById<TextView>(R.id.itemTitle).text = "Blade Runner  •  1h 57m  •  1982"
		listOf(R.id.yearRatingSeparator, R.id.starIcon, R.id.communityRating, R.id.ratingSeparator, R.id.tomatoIcon, R.id.criticRating)
			.forEach { root.findViewById<View>(it).visibility = View.VISIBLE }
		root.findViewById<TextView>(R.id.communityRating).text = "7.9"
		root.findViewById<TextView>(R.id.criticRating).text = "89%"
		root.findViewById<android.widget.ImageView>(R.id.tomatoIcon).setImageResource(R.drawable.ic_rt_fresh)
		root.findViewById<TextView>(R.id.counter).text = "2 | 240"
		root.findViewById<TextView>(R.id.statusText).text = "Unwatched from Movies sorted by Name"

		// Two rows of posters
		val grid = root.findViewById<FrameLayout>(R.id.rowsFragment)
		val rows = LinearLayout(activity).apply {
			orientation = LinearLayout.VERTICAL
			clipChildren = false
			clipToPadding = false
			setPadding(16.dp(activity), 8.dp(activity), 0, 0)
		}
		repeat(2) { line ->
			rows.addView(row(activity, movies.mapIndexed { index, title -> card(activity, index + line * 3, title, 96, 144, unwatched = if (index == 3) 5 else -1) }))
		}
		grid.clipChildren = false
		grid.addView(rows)

		if (LookViews.isLook(activity)) BrowseGridLook.styleHeader(root)
		return root
	}

	@Test
	fun libraryGrid() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val root = gridPage(activity)

		// Focus on a letter of the side bar
		val letters = root.findViewById<ViewGroup>(R.id.alphabetSidebar).getChildAt(0) as LinearLayout
		val picker = letters.getChildAt(0) as VerticalAlphaPickerView
		picker.children.filterIsInstance<Button>().first { it.text == "D" }.focus()
		capture("grid_letters_$name")

		// Focus on a toolbar button
		root.findViewById<LinearLayout>(R.id.toolBar).getChildAt(0).focus()
		capture("grid_toolbar_$name")
	}
}
