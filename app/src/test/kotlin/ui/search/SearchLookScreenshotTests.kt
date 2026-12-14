package org.jellyfin.androidtv.ui.search

import android.app.Application
import android.os.Looper
import android.widget.FrameLayout
import androidx.annotation.StyleRes
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.ComposeView
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.base.JellyfinLookTheme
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
 * The search page with results and without, in each look and in a theme of the legacy Classic look, saved in
 * app/build/outputs/screenshots/search. The pictures don't load in the tests: the looks show their placeholder.
 */
@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class SearchLookScreenshotTests {
	private val looks = listOf(
		Triple("classic", HomeStyle.CLASSIC, R.style.Theme_Jellyfin_MutedPurple),
		Triple("ember", HomeStyle.EMBER, R.style.Theme_Jellyfin_Ember),
		Triple("lumina", HomeStyle.LUMINA, R.style.Theme_Jellyfin_Lumina),
		Triple("nocturne", HomeStyle.NOCTURNE, R.style.Theme_Jellyfin_Nocturne),
	)

	private fun item(type: BaseItemKind, name: String, series: String? = null, season: Int? = null, episode: Int? = null) = BaseItemDto(
		id = UUID.nameUUIDFromBytes(name.toByteArray()),
		type = type,
		name = name,
		seriesName = series,
		parentIndexNumber = season,
		indexNumber = episode,
	)

	private val results = listOf(
		SearchResultGroup(
			R.string.lbl_movies,
			listOf("Dune", "Dune: Part Two", "Dunkirk", "The Dunes", "Dune Drifter", "Under the Dune").map { item(BaseItemKind.MOVIE, it) },
		),
		SearchResultGroup(
			R.string.lbl_episodes,
			listOf(
				item(BaseItemKind.EPISODE, "The Dune Sea", "Desert Tales", 1, 3),
				item(BaseItemKind.EPISODE, "Dunes at Dawn", "Wild Coasts", 2, 1),
				item(BaseItemKind.EPISODE, "Beyond the Dunes", "Desert Tales", 1, 8),
			),
		),
	)

	private lateinit var focusManager: FocusManager

	@OptIn(ExperimentalRoborazziApi::class)
	private fun capture(name: String) {
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(800))
		captureScreenRoboImage("build/outputs/screenshots/search/$name.png")
	}

	private fun show(
		@StyleRes theme: Int,
		look: HomeStyle,
		query: String,
		results: List<SearchResultGroup>,
		moves: List<FocusDirection> = emptyList(),
	): ThemedTestActivity {
		ThemedTestActivity.themeRes = theme
		val activity = Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()
		content.addView(ComposeView(activity).apply {
			setContent {
				val field = remember { FocusRequester() }
				JellyfinLookTheme(look = look) {
					SearchLayout(
						query = query,
						results = results,
						onQueryChange = {},
						onSearch = {},
						onClear = {},
						onSearchFocusChanged = {},
						onVoiceSearch = {},
						onItemClicked = {},
						imageUrl = { _, _, _ -> null },
						searchFieldFocusRequester = field,
					)
				}
				focusManager = LocalFocusManager.current
				val inputMode = LocalInputModeManager.current
				LaunchedEffect(Unit) {
					// Like a TV: the tests run in touch mode, where the cards can't take focus
					inputMode.requestInputMode(InputMode.Keyboard)
					field.requestFocus()
				}
			}
		})
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
		// Like the remote's arrows
		moves.forEach {
			focusManager.moveFocus(it)
			shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		}
		return activity
	}

	@Test
	fun results() = looks.forEach { (name, look, theme) ->
		// From the search field down into the movies, and one to the right
		show(theme, look, "dune", results, listOf(FocusDirection.Down, FocusDirection.Right))
		capture("results_$name")
	}

	@Test
	fun empty() = looks.forEach { (name, look, theme) ->
		show(theme, look, "", emptyList())
		capture("empty_$name")
	}
}
