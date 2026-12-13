package org.jellyfin.androidtv.ui.home.looks.lumina

import android.content.Context
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import io.mockk.mockk
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.preference.LiveTvPreferences
import org.jellyfin.androidtv.preference.SystemPreferences
import org.jellyfin.androidtv.preference.TelemetryPreferences
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.UserSettingPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentRepositoryImpl
import org.jellyfin.androidtv.ui.settings.NoSettingsActions
import org.jellyfin.androidtv.ui.settings.SettingHandler
import org.jellyfin.androidtv.ui.settings.SettingItem
import org.jellyfin.androidtv.ui.settings.SettingsBuild
import org.jellyfin.androidtv.ui.settings.SettingsCategory
import org.jellyfin.androidtv.ui.settings.SettingsData
import org.jellyfin.androidtv.ui.settings.SettingsDefinitions
import org.jellyfin.androidtv.ui.settings.SettingsDevice
import org.jellyfin.androidtv.ui.settings.SettingsOverlay
import org.jellyfin.androidtv.ui.settings.SettingsStores
import org.jellyfin.androidtv.ui.settings.SettingsUiState
import org.jellyfin.androidtv.ui.settings.storedColor
import org.jellyfin.preference.Preference
import org.jellyfin.sdk.api.client.ApiClient
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The settings of the home looks in the Lumina look, built from the real pages with the default settings.
 */
class LuminaSettingsScreenshotTests : LookScreenshotTest() {
	private companion object {
		/**
		 * Time for Back to move focus, and for a page to open or close.
		 */
		private const val STEP_MILLIS = 600L
	}

	private val context: Context get() = RuntimeEnvironment.getApplication()

	// Nothing is loaded from or saved to a server here
	private val api = mockk<ApiClient>(relaxed = true)

	private val stores by lazy {
		val user = UserPreferences(context)
		SettingsStores(
			user = user,
			userSettings = UserSettingPreferences(context),
			authentication = AuthenticationPreferences(context),
			telemetry = TelemetryPreferences(context),
			system = SystemPreferences(context),
			liveTv = LiveTvPreferences(api),
			segments = MediaSegmentRepositoryImpl(user, api),
		)
	}

	private val data = SettingsData(
		device = SettingsDevice(version = "test", model = "Android TV", tv = true, sdk = 35),
		user = SampleLookData.user,
		serverName = "Home server",
		bitrates = listOf("200", "120", "40", "10", "0.42"),
	)

	/**
	 * The settings showing [category], with what [overlay] picks from its page over the items.
	 */
	private fun state(
		category: SettingsCategory,
		overlay: (SettingsBuild) -> SettingsOverlay? = { null },
	): SettingsUiState {
		val definitions = SettingsDefinitions(stores)
		val build = definitions.page(category, data)
		return SettingsUiState(
			look = HomeStyle.LUMINA,
			categories = definitions.categories(data),
			category = category,
			page = build.page,
			overlay = overlay(build),
		)
	}

	/**
	 * The item of a page that changes [preference].
	 */
	private fun SettingsBuild.itemFor(preference: Preference<*>): SettingItem {
		val id = handlers.entries.single { preference.key in it.value.keys }.key
		return page.items.single { it.id == id }
	}

	/**
	 * Where the settings listen for Back: the activity's dispatcher, which the remote's Back button goes through.
	 */
	private var backDispatcher: OnBackPressedDispatcher? = null

	private fun pressBack() {
		checkNotNull(backDispatcher) { "No Back dispatcher" }.onBackPressed()
		waitFor(STEP_MILLIS)
	}

	@Composable
	private fun Settings(state: SettingsUiState) {
		val view = LocalView.current
		SideEffect { backDispatcher = view.findViewTreeOnBackPressedDispatcherOwner()?.onBackPressedDispatcher }
		LuminaSettings(state, NoSettingsActions)
	}

	/**
	 * OK on the focused category opens its page.
	 */
	private fun openPage() {
		press(Key.DirectionCenter)
		waitFor(STEP_MILLIS)
	}

	/**
	 * The settings open on the category list, with focus on the profile.
	 */
	@Test
	fun defaultState() {
		val state = state(SettingsCategory.PROFILE)
		capture("lumina_settings") { Settings(state) }
	}

	/**
	 * Further down the category list, which scrolls to keep the focused category in view.
	 */
	@Test
	fun categoriesScrolled() {
		val state = state(SettingsCategory.PROFILE)
		capture("lumina_settings_categories_scrolled", prepare = { press(Key.DirectionDown, times = 9) }) { Settings(state) }
	}

	/**
	 * OK opens the page of the category, with focus on its first item: the items grouped on panels, with the titles
	 * of their sections above them.
	 */
	@Test
	fun playback() {
		val state = state(SettingsCategory.PLAYBACK)
		capture("lumina_settings_playback", prepare = ::openPage) { Settings(state) }
	}

	/**
	 * Further down a page, the list scrolls just enough to keep the focused item in view.
	 */
	@Test
	fun playbackScrolled() {
		val state = state(SettingsCategory.PLAYBACK)
		capture(
			name = "lumina_settings_playback_scrolled",
			prepare = {
				openPage()
				press(Key.DirectionDown, times = 8)
			},
		) { Settings(state) }
	}

	/**
	 * Back from a page goes to the category list, with focus on the category.
	 */
	@Test
	fun backToCategories() {
		val state = state(SettingsCategory.PLAYBACK)
		capture(
			name = "lumina_settings_back",
			prepare = {
				openPage()
				pressBack()
			},
		) { Settings(state) }
	}

	/**
	 * The options of a choice on a panel over the page: the chosen colour has a check mark, and every colour its
	 * swatch.
	 */
	@Test
	fun choice() {
		val state = state(SettingsCategory.SUBTITLES) {
			SettingsOverlay.Options(it.itemFor(UserPreferences.subtitlesTextColor) as SettingItem.Choice)
		}
		capture("lumina_settings_choice") { Settings(state) }
	}

	/**
	 * The subtitle sample stays at the top, here with a half see-through background, and the first item has focus.
	 */
	@Test
	fun subtitles() {
		stores.user[UserPreferences.subtitlesBackgroundColor] = storedColor(0x99000000L)
		val state = state(SettingsCategory.SUBTITLES)
		capture("lumina_settings_subtitles", prepare = ::openPage) { Settings(state) }
	}

	/**
	 * A slider on a panel over the page.
	 */
	@Test
	fun slider() {
		val state = state(SettingsCategory.PLAYBACK) {
			SettingsOverlay.Slider(it.itemFor(UserPreferences.playerControlsHideDuration) as SettingItem.Slider)
		}
		capture("lumina_settings_slider") { Settings(state) }
	}

	/**
	 * Waiting for a button of the remote, with Cancel focused.
	 */
	@Test
	fun keyCapture() {
		val state = state(SettingsCategory.PLAYBACK) {
			SettingsOverlay.KeyCapture(it.itemFor(UserPreferences.shortcutAudioTrack) as SettingItem.KeyCapture)
		}
		capture("lumina_settings_key") { Settings(state) }
	}

	/**
	 * The question before signing out on a panel over the profile, with Cancel focused.
	 */
	@Test
	fun confirmation() {
		val state = state(SettingsCategory.PROFILE) {
			val signOut = it.handlers.getValue("sign_out") as SettingHandler.Action
			SettingsOverlay.Confirm(checkNotNull(signOut.confirmation))
		}
		capture("lumina_settings_confirmation") { Settings(state) }
	}

	/**
	 * The Playback page in Hungarian, where most words are longer.
	 */
	@Test
	@Config(qualifiers = "+hu")
	fun hungarian() {
		val state = state(SettingsCategory.PLAYBACK)
		capture("lumina_settings_hu", prepare = ::openPage) { Settings(state) }
	}

	/**
	 * The category list in Hungarian.
	 */
	@Test
	@Config(qualifiers = "+hu")
	fun hungarianCategories() {
		val state = state(SettingsCategory.PROFILE)
		capture("lumina_settings_hu_categories") { Settings(state) }
	}
}
