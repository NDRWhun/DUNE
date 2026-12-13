package org.jellyfin.androidtv.ui.home.looks.shared

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders home looks with [SampleLookData] on a 1920x1080 TV screen (960x540 dp) and saves them as PNG files
 * in app/build/outputs/screenshots, which the screenshots job in CI uploads.
 *
 * Run them with `./gradlew testEnhancedDebugUnitTest -Pscreenshots` (add `--tests '*EmberScreenshotTests'` for
 * a single look). Without `-Pscreenshots` they are skipped, so the normal unit tests stay fast.
 *
 * The app isn't started (no Koin, no server): a look only gets its state, actions and the composition locals
 * set here. Fonts can't be downloaded, so text uses the system font.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
abstract class LookScreenshotTest {
	private companion object {
		/**
		 * Time for the first frames, initial focus and focus animations.
		 */
		private const val SETTLE_MILLIS = 1_000L

		/**
		 * Time after each key press, long enough for focus and scroll animations.
		 */
		private const val KEY_MILLIS = 600L
	}

	@get:Rule
	val compose = createComposeRule()

	/**
	 * Shows [content] and saves it as `build/outputs/screenshots/[name].png`. [prepare] runs once the first
	 * frames are drawn and initial focus is set, for example to move focus with [press].
	 */
	protected fun capture(
		name: String,
		prepare: () -> Unit = {},
		content: @Composable () -> Unit,
	) {
		// The clock only moves when a test moves it, so animations and timers end up the same in every run
		compose.mainClock.autoAdvance = false
		compose.setContent {
			CompositionLocalProvider(
				LocalLookImageSource provides SampleLookImageSource,
				LocalLookClock provides SampleLookData.clock,
				content = content,
			)
		}
		advance(SETTLE_MILLIS)

		prepare()
		advance(SETTLE_MILLIS)

		compose.onRoot().captureRoboImage("build/outputs/screenshots/$name.png")
	}

	/**
	 * Presses a remote key [times] times, like a D-pad direction, and waits for the animations it starts.
	 */
	@OptIn(ExperimentalTestApi::class)
	protected fun press(key: Key, times: Int = 1) = repeat(times) {
		compose.onRoot().performKeyInput { pressKey(key) }
		advance(KEY_MILLIS)
	}

	/**
	 * Lets [millis] pass, for example to show an auto-advancing hero on its next slide.
	 */
	protected fun waitFor(millis: Long) = advance(millis)

	/**
	 * Moves the clock [millis] forward, after waiting for the UI to be idle (which doesn't move the clock).
	 * Without the wait, a change made by the last key or Back that starts no animation can be missing from the
	 * screenshot, for example focus going up to a menu: the frames that the clock runs don't pick it up.
	 */
	private fun advance(millis: Long) {
		compose.waitForIdle()
		compose.mainClock.advanceTimeBy(millis)
	}
}
