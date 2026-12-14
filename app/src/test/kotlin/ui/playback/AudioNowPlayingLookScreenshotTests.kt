package org.jellyfin.androidtv.ui.playback

import android.app.Application
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.databinding.FragmentAudioNowPlayingBinding
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.theme.ThemedTestActivity
import coil3.ImageLoader
import io.mockk.mockk
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.auth.repository.UserRepositoryImpl
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.ImageHelper
import org.jellyfin.sdk.api.client.ApiClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/**
 * The music player screen in each look and in a theme of the legacy Classic look, saved in
 * app/build/outputs/screenshots/music: the layout of the screen, styled like the screen does it, without the queue
 * and the clock (they need the app's services). Play has focus, repeat is on.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class AudioNowPlayingLookScreenshotTests {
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
				single<UserRepository> { UserRepositoryImpl() }
				single<NavigationRepository> { mockk(relaxed = true) }
				single<ApiClient> { mockk(relaxed = true) }
				single<ImageHelper> { mockk(relaxed = true) }
			})
		}
	}

	@After
	fun stopServices() = stopKoin()

	@OptIn(ExperimentalRoborazziApi::class)
	@Test
	fun nowPlaying() = themes.forEach { (name, theme) ->
		ThemedTestActivity.themeRes = theme
		InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
		val activity = Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()

		val binding = FragmentAudioNowPlayingBinding.inflate(LayoutInflater.from(activity), content, true)
		if (LookViews.isLook(activity)) AudioNowPlayingLook.style(binding)

		binding.artistTitle.text = "The Fremen Ensemble"
		binding.genreRow.text = "Ambient  •  Soundtrack"
		binding.song.text = "Water of Life"
		binding.album.text = "Songs of the Deep Desert"
		binding.track.text = "3 of 12"
		binding.currentPos.text = "1:24"
		binding.remainingTime.text = "-2:10"
		binding.playerProgress.max = 100
		binding.playerProgress.progress = 40
		binding.counter.text = "3 | 12"
		binding.poster.setImageDrawable(GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF3D2C1E.toInt(), 0xFFD4A373.toInt())))
		binding.poster.clipToOutline = true
		binding.repeatBtn.isActivated = true
		binding.prevBtn.isEnabled = false

		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		binding.playPauseBtn.isFocusableInTouchMode = true
		binding.playPauseBtn.requestFocus()
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
		activity.window.decorView.jumpDrawablesToCurrentState()
		captureScreenRoboImage("build/outputs/screenshots/music/now_playing_$name.png")
	}
}
