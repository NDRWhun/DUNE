package org.jellyfin.androidtv.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil3.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.avatar.AvatarActivity
import org.jellyfin.androidtv.ui.home.looks.shared.CoilLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.LocalLookImageSource
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.ui.preference.PreferencesActivity
import org.jellyfin.androidtv.ui.preference.category.checkForAppUpdates
import org.jellyfin.androidtv.ui.preference.screen.LicensesScreen
import org.jellyfin.androidtv.ui.startup.StartupActivity
import org.jellyfin.androidtv.util.AppUpdater
import org.jellyfin.androidtv.util.LocaleUtils
import org.jellyfin.androidtv.util.applyTheme
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import timber.log.Timber

/**
 * The settings of the home looks, opened from the Ember, Lumina and Nocturne home screens. It covers the home
 * screen completely, so the home starts again when the settings close and shows what changed, a new look included.
 */
class LookSettingsActivity : FragmentActivity() {
	companion object {
		/**
		 * The name of the [HomeStyle] the settings were opened from. They keep it while Classic is chosen.
		 */
		const val EXTRA_LOOK = "look"

		/**
		 * Time for the settings to reach the storage before the app restarts.
		 */
		private const val RESTART_DELAY_MILLIS = 200L
	}

	private val viewModel: SettingsViewModel by viewModel()
	private val api: ApiClient by inject()
	private val imageLoader: ImageLoader by inject()
	private val sessionRepository: SessionRepository by inject()
	private val mediaManager: MediaManager by inject()
	private val appUpdater: AppUpdater by inject()

	// An activity opened from here covers the settings while they are still in use
	private var openedOtherActivity = false

	override fun attachBaseContext(newBase: Context) {
		super.attachBaseContext(LocaleUtils.wrapContext(newBase))
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		// The theme of the look, for the dialogs opened from here (like the update dialogs). Only set, never
		// recreated: the settings draw their look themselves and a new look shows when they close.
		applyTheme(recreate = false)
		super.onCreate(savedInstanceState)

		val look = intent.getStringExtra(EXTRA_LOOK)
			?.let { name -> HomeStyle.entries.firstOrNull { it.name == name } }
			?.takeIf { it != HomeStyle.CLASSIC }
			?: HomeStyle.LUMINA
		viewModel.start(look)

		val imageSource = CoilLookImageSource(applicationContext, api, imageLoader)
		setContentView(ComposeView(this).apply {
			setContent {
				val state by viewModel.state.collectAsStateWithLifecycle()
				CompositionLocalProvider(LocalLookImageSource provides imageSource) {
					state?.let { LookSettings(it, viewModel) }
				}
			}
		})

		lifecycleScope.launch {
			repeatOnLifecycle(Lifecycle.State.STARTED) {
				viewModel.events.collect(::handle)
			}
		}
	}

	override fun onResume() {
		super.onResume()
		openedOtherActivity = false

		// The session ended while DUNE was in the background: the home screen goes back to the sign-in
		if (sessionRepository.currentSession.value == null) finish()
	}

	override fun onStop() {
		super.onStop()
		viewModel.save()

		// Like the home screen: leaving DUNE from here ends the session when the sign-in settings ask for that
		if (!isChangingConfigurations && !isFinishing && !openedOtherActivity) {
			lifecycleScope.launch(Dispatchers.IO) {
				Timber.d("Left the look settings, cleaning up session")
				sessionRepository.restoreSession(destroyOnly = true)
			}
		}
	}

	@Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
	override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
		super.startActivityForResult(intent, requestCode, options)
		openedOtherActivity = true
	}

	private fun handle(event: SettingsEvent) {
		when (event) {
			SettingsEvent.Close -> finish()
			SettingsEvent.ChangeAvatar -> startActivity(Intent(this, AvatarActivity::class.java))
			SettingsEvent.SwitchUser -> switchUser()
			SettingsEvent.Restart -> restart()
			SettingsEvent.CheckForUpdates -> checkForAppUpdates(this, appUpdater, lifecycleScope)
			SettingsEvent.OpenLicenses -> startActivity(
				Intent(this, PreferencesActivity::class.java)
					.putExtra(PreferencesActivity.EXTRA_SCREEN, LicensesScreen::class.qualifiedName),
			)

			is SettingsEvent.Message -> Toast.makeText(this, event.text.resolve(this), Toast.LENGTH_LONG).show()
		}
	}

	/**
	 * Ends the session and shows the sign-in, like Switch user on the home screen. The home screen under the
	 * settings closes too.
	 */
	private fun switchUser() {
		mediaManager.clearAudioQueue()
		sessionRepository.destroyCurrentSession()

		startActivity(
			Intent(this, StartupActivity::class.java)
				.putExtra(StartupActivity.EXTRA_HIDE_SPLASH, true)
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
		)
		finish()
	}

	/**
	 * Starts the app again, for settings that only apply when it starts, like the language.
	 */
	private fun restart() {
		val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
		val restartIntent = Intent.makeRestartActivityTask(launchIntent?.component)
		Handler(Looper.getMainLooper()).postDelayed({
			startActivity(restartIntent)
			Runtime.getRuntime().exit(0)
		}, RESTART_DELAY_MILLIS)
	}
}
