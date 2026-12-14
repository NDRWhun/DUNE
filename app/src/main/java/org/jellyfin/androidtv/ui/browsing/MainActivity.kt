package org.jellyfin.androidtv.ui.browsing

import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.app.SearchManager
import android.provider.MediaStore
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.homeStyle
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.databinding.ActivityMainBinding
import org.jellyfin.androidtv.integration.LeanbackChannelWorker
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.ScreensaverViewModel
import org.jellyfin.androidtv.ui.background.AppBackground
import org.jellyfin.androidtv.ui.intro.StartupIntro
import org.jellyfin.androidtv.ui.intro.shouldPlayIntroOnStart
import org.jellyfin.androidtv.ui.navigation.NavigationAction
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.playback.ExternalPlayerActivity
import org.jellyfin.androidtv.ui.playback.stillwatching.StillWatchingTracker
import org.jellyfin.androidtv.ui.screensaver.InAppScreensaver
import org.jellyfin.androidtv.ui.settings.LookSettingsActivity
import org.jellyfin.androidtv.ui.startup.StartupActivity
import org.jellyfin.androidtv.data.eventhandling.SocketHandler
import org.jellyfin.androidtv.util.applyTheme
import org.jellyfin.androidtv.util.isMediaSessionKeyEvent
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.jellyfin.androidtv.util.LocaleUtils
import android.content.Context
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import timber.log.Timber
import java.util.UUID
import kotlin.math.min

class MainActivity : FragmentActivity() {
	override fun attachBaseContext(newBase: Context) {
		super.attachBaseContext(LocaleUtils.wrapContext(newBase))
	}
	private val navigationRepository by inject<NavigationRepository>()
	private val sessionRepository by inject<SessionRepository>()
	private val userRepository by inject<UserRepository>()
	private val screensaverViewModel by viewModel<ScreensaverViewModel>()
	private val stillWatchingTracker by inject<StillWatchingTracker>()
	private val workManager by inject<WorkManager>()
	private val socketHandler by inject<SocketHandler>()
	private val api by inject<ApiClient>()
	private val userPreferences by inject<UserPreferences>()

	private lateinit var binding: ActivityMainBinding

	private var isAtRoot = true

	// DUNE opened its external player or another app, which covers this activity while it is still in use
	private var openedOtherActivity = false
	// The system screensaver is running on top of DUNE
	private var isDreaming = false
	// onStop kept the session for one of the two reasons above
	private var keptSessionInBackground = false
	private val systemStateReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			when (intent.action) {
				Intent.ACTION_DREAMING_STARTED -> isDreaming = true
				Intent.ACTION_DREAMING_STOPPED -> isDreaming = false
				// Going to standby ends a session that was kept while DUNE was covered
				Intent.ACTION_SCREEN_OFF -> if (keptSessionInBackground) endSessionIfRequired()
			}
		}
	}

	private val backPressedCallback = object : OnBackPressedCallback(true) {
		override fun handleOnBackPressed() {
			if (navigationRepository.canGoBack) {
				navigationRepository.goBack()
				isAtRoot = !navigationRepository.canGoBack
			} else if (isAtRoot) {
				showExitConfirmation()
			} else {
				// Shouldn't normally get here, but just in case
				finish()
			}
		}
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		applyTheme(recreate = false)

		super.onCreate(savedInstanceState)

		// Initialize view binding first
		binding = ActivityMainBinding.inflate(layoutInflater)
		setContentView(binding.root)

		// Watch the system screensaver and standby, onStop uses them to decide about the session
		ContextCompat.registerReceiver(this, systemStateReceiver, IntentFilter().apply {
			addAction(Intent.ACTION_DREAMING_STARTED)
			addAction(Intent.ACTION_DREAMING_STOPPED)
			addAction(Intent.ACTION_SCREEN_OFF)
		}, ContextCompat.RECEIVER_NOT_EXPORTED)

		if (!validateAuthentication()) return

		// Setup screensaver and background
		binding.background.setContent { AppBackground() }
		binding.screensaver.setContent { InAppScreensaver() }

		// Setup screen on/off state observer
		screensaverViewModel.keepScreenOn.flowWithLifecycle(lifecycle, Lifecycle.State.RESUMED)
			.onEach { keepScreenOn ->
				if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
				else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
			}.launchIn(lifecycleScope)

		// The optional intro when the app opens: once per start of the app, before the home screen
		val firstStart = StartupIntro.takeFirstStart()
		val playIntro = shouldPlayIntroOnStart(
			enabled = userPreferences[UserPreferences.playIntroOnStart],
			firstStart = firstStart,
			restored = savedInstanceState != null,
			opensContent = intent?.opensContent() == true,
		)
		val startDestination = if (playIntro) Destinations.startupIntro else null

		// Setup back press handler
		onBackPressedDispatcher.addCallback(this, backPressedCallback)
		if (savedInstanceState == null) {
			navigationRepository.reset(startDestination, clearHistory = true)
		}
		isAtRoot = !navigationRepository.canGoBack

		// Setup navigation
		navigationRepository.currentAction
			.flowWithLifecycle(lifecycle, Lifecycle.State.STARTED)
			.onEach { action ->
				handleNavigationAction(action)
				isAtRoot = !navigationRepository.canGoBack
				screensaverViewModel.notifyInteraction(false)
			}.launchIn(lifecycleScope)

		// Trigger initial navigation if this is a fresh start
		if (savedInstanceState == null) {
			navigationRepository.reset(startDestination, clearHistory = true)
		}
	}

	/**
	 * Whether the intent opens something of its own, like an item or a search, see [handleIntent].
	 */
	private fun Intent.opensContent(): Boolean = action == Intent.ACTION_SEARCH ||
		action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH ||
		getStringExtra("ItemId") != null ||
		(action == Intent.ACTION_VIEW && data != null)

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		setIntent(intent) // Important: Update the intent so getIntent() returns the latest one
		Timber.d("onNewIntent: ${intent.data}")
		Timber.d("Intent action: ${intent.action}")
		Timber.d("Intent extras: ${intent.extras?.keySet()?.joinToString()}")

		// Handle the intent in onResume to ensure the activity is fully created
		handleIntent(intent)
	}

	private fun handleIntent(intent: Intent) {
		try {
			// Search requested by the system, for example the TV's global search
			if (intent.action == Intent.ACTION_SEARCH) {
				val query = intent.getStringExtra(SearchManager.QUERY)
				// Clear the intent so onResume does not handle it a second time
				setIntent(Intent())
				navigationRepository.reset(clearHistory = true)
				navigationRepository.navigate(Destinations.search(query))
				return
			}

			// Check for item ID in extras, or in the data of a view intent (global search results)
			val itemId = intent.getStringExtra("ItemId")
				?: intent.data?.takeIf { intent.action == Intent.ACTION_VIEW }?.toString()?.toUUIDOrNull()?.toString()
				?: return
			val isUserView = intent.getBooleanExtra("ItemIsUserView", false)
			val itemType = intent.getStringExtra("ItemType")
			val searchQuery = if (intent.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
				intent.getStringExtra(SearchManager.QUERY) ?: ""
			} else null
			val startPlayback = !searchQuery.isNullOrBlank()

			// Clear the intent so onResume does not handle it a second time
			setIntent(Intent())
			navigationRepository.reset(clearHistory = true)
			lifecycleScope.launch {
				try {
					val destination = when (itemType) {
						"COLLECTION_FOLDER" -> {
							val item = BaseItemDto(
								id = UUID.fromString(itemId),
								type = BaseItemKind.COLLECTION_FOLDER,
								mediaType = MediaType.UNKNOWN,
								name = "",
								displayPreferencesId = itemId.toString()
							)
							Destinations.libraryBrowser(item)
						}
						"BOX_SET" -> {
							val item = BaseItemDto(
								id = UUID.fromString(itemId),
								type = BaseItemKind.BOX_SET,
								mediaType = MediaType.UNKNOWN,
								name = "",
								displayPreferencesId = itemId.toString()
							)
							Destinations.collectionBrowser(item)
						}
						else -> {
							val item = BaseItemDto(
								id = UUID.fromString(itemId),
								type = if (isUserView) BaseItemKind.USER_VIEW else BaseItemKind.FOLDER,
								mediaType = MediaType.UNKNOWN,
								name = "",
								displayPreferencesId = itemId.toString()
							)
							Destinations.itemDetails(item.id!!)
						}
					}

					navigationRepository.navigate(destination)
				} catch (e: Exception) {
					Timber.e(e, "Error in async navigation handling")
				}
			}
		} catch (e: Exception) {
			Timber.e(e, "Error handling intent navigation")
		}
	}

	override fun onResume() {
		super.onResume()

		// Back in DUNE, nothing covers this activity any more (also when an activity opened from here
		// closed right away, or a screensaver end was not reported)
		openedOtherActivity = false
		isDreaming = false
		keptSessionInBackground = false

		if (!validateAuthentication()) return

		applyTheme()

		screensaverViewModel.activityPaused = false

		// Ensure WebSocket connection is active
		lifecycleScope.launch(Dispatchers.IO) {
			try {
				socketHandler.updateSession()
				Timber.i("WebSocket session updated in MainActivity.onResume")
			} catch (e: Exception) {
				Timber.e(e, "Failed to update WebSocket session in MainActivity.onResume")
			}
		}

		// Handle any pending intents when the activity is resumed
		intent?.let { currentIntent ->
			handleIntent(currentIntent)
		}
	}

	private fun validateAuthentication(): Boolean {
		if (sessionRepository.currentSession.value == null || userRepository.currentUser.value == null) {
			Timber.w("Activity ${this::class.qualifiedName} started without a session, bouncing to StartupActivity")
			startActivity(Intent(this, StartupActivity::class.java))
			finish()
			return false
		}

		return true
	}

	override fun onPause() {
		super.onPause()

		screensaverViewModel.activityPaused = true
	}

	override fun onStop() {
		super.onStop()

		workManager.enqueue(OneTimeWorkRequestBuilder<LeanbackChannelWorker>().build())

		// Keep the session while DUNE's external player, an app opened from DUNE or the system
		// screensaver covers this activity, so coming back keeps working. Any other stop (Home,
		// another app or input, standby, finishing) ends it when the sign-in settings ask for that.
		if (isChangingConfigurations) {
			// Recreated for a theme or configuration change (applyTheme does this once after every
			// start), the new instance carries on with the session
			Timber.d("MainActivity recreated, keeping session")
		} else if (!isFinishing && (openedOtherActivity || isDreaming)) {
			Timber.d("MainActivity covered by another activity or the screensaver, keeping session")
			keptSessionInBackground = true
		} else {
			endSessionIfRequired()
		}
	}

	override fun onDestroy() {
		unregisterReceiver(systemStateReceiver)

		super.onDestroy()
	}

	@Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
	override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
		super.startActivityForResult(intent, requestCode, options)

		// Only reached when the activity was started. Remember whether it is DUNE's external player, the
		// settings of the home looks (they end the session themselves when DUNE is left from there) or
		// another app, for example a trailer, so that onStop keeps the session while it is shown.
		val component = intent.component
		openedOtherActivity = component == null || component.packageName != packageName ||
			component.className == ExternalPlayerActivity::class.java.name ||
			component.className == LookSettingsActivity::class.java.name
	}

	/**
	 * Ends the session when "Always authenticate" is enabled or automatic sign-in is set to
	 * disabled. In all other cases restoreSession(destroyOnly = true) keeps it.
	 */
	private fun endSessionIfRequired() {
		keptSessionInBackground = false
		lifecycleScope.launch(Dispatchers.IO) {
			Timber.d("Left MainActivity, cleaning up session")
			sessionRepository.restoreSession(destroyOnly = true)
		}
	}

	private fun handleNavigationAction(action: NavigationAction) {
		screensaverViewModel.notifyInteraction(true)

		when (action) {
			is NavigationAction.NavigateFragment -> binding.contentView.navigate(action)
			NavigationAction.GoBack -> binding.contentView.goBack()

			NavigationAction.Nothing -> Unit
		}
	}

	// Forward key events to fragments
	private fun Fragment.onKeyEvent(keyCode: Int, event: KeyEvent?): Boolean {
		var result = childFragmentManager.fragments.any { it.onKeyEvent(keyCode, event) }
		if (!result && this is View.OnKeyListener) result = onKey(currentFocus, keyCode, event)
		return result
	}

	private fun onKeyEvent(keyCode: Int, event: KeyEvent?): Boolean {
		// Ignore the key event that closes the screensaver
		if (screensaverViewModel.visible.value) {
			screensaverViewModel.notifyInteraction(canCancel = event?.action == KeyEvent.ACTION_UP)
			return true
		}

		return supportFragmentManager.fragments
			.any { it.onKeyEvent(keyCode, event) }
	}

	override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean =
		onKeyEvent(keyCode, event) || super.onKeyDown(keyCode, event)

	override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean =
		onKeyEvent(keyCode, event) || super.onKeyUp(keyCode, event)

	override fun onKeyLongPress(keyCode: Int, event: KeyEvent?): Boolean =
		onKeyEvent(keyCode, event) || super.onKeyUp(keyCode, event)

	override fun onUserInteraction() {
		super.onUserInteraction()

		screensaverViewModel.notifyInteraction(false)
		stillWatchingTracker.notifyInteraction()
	}

	@Suppress("RestrictedApi") // False positive
	override fun dispatchKeyEvent(event: KeyEvent): Boolean {
		// Ignore the key event that closes the screensaver
		if (!event.isMediaSessionKeyEvent() && screensaverViewModel.visible.value) {
			screensaverViewModel.notifyInteraction(canCancel = event.action == KeyEvent.ACTION_UP)
			return true
		}

		@Suppress("RestrictedApi") // False positive
		return super.dispatchKeyEvent(event)
	}

	@Suppress("RestrictedApi") // False positive
	override fun dispatchKeyShortcutEvent(event: KeyEvent): Boolean {
		// Ignore the key event that closes the screensaver
		if (!event.isMediaSessionKeyEvent() && screensaverViewModel.visible.value) {
			screensaverViewModel.notifyInteraction(canCancel = event.action == KeyEvent.ACTION_UP)
			return true
		}

		@Suppress("RestrictedApi") // False positive
		return super.dispatchKeyShortcutEvent(event)
	}

	override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
		// Ignore the touch event that closes the screensaver
		if (screensaverViewModel.visible.value) {
			screensaverViewModel.notifyInteraction(true)
			return true
		}

		return super.dispatchTouchEvent(ev)
	}

	private fun showExitConfirmation() {
		// The Ember, Lumina and Nocturne themes have a dialog of their own
		if (userPreferences[UserPreferences.appTheme].homeStyle != null) {
			showLookExitConfirmation()
			return
		}

		val dialog = AlertDialog.Builder(this, R.style.ExitDialogTheme).apply {
			setMessage(R.string.exit_app_message)
			setPositiveButton(R.string.yes) { _, _ ->
				// Force close the app completely
				finishAffinity()
				android.os.Process.killProcess(android.os.Process.myPid())
				System.exit(0)
			}
			setNegativeButton(R.string.no) { dialog, _ -> dialog.dismiss() }
			setCancelable(true)
		}

		val alertDialog = dialog.create()
		val displayMetrics = applicationContext.resources.displayMetrics
		val screenWidth = min(displayMetrics.widthPixels, displayMetrics.heightPixels)

		alertDialog.window?.let { window ->
			// Set the background drawable
			val drawable = ContextCompat.getDrawable(this@MainActivity, R.drawable.exit_dialog_background)
			window.setBackgroundDrawable(drawable)

			// Set dialog width to 35% of screen width for a more compact look
			val params = WindowManager.LayoutParams().apply {
				copyFrom(window.attributes)
				width = (screenWidth * 0.35).toInt()
				height = WindowManager.LayoutParams.WRAP_CONTENT
				gravity = Gravity.CENTER
			}
			window.attributes = params
		}

		alertDialog.show()

		// Style the message with proper spacing and larger text
		val messageView = alertDialog.findViewById<android.widget.TextView>(android.R.id.message)
		messageView?.apply {
			gravity = Gravity.CENTER
			setTextColor(Color.WHITE)
			textSize = 16f  // Increased from 14f to 16f for better readability
			// Add more bottom padding to create space above buttons
			setPadding(24, 24, 24, 32)
		}

		try {
			val positiveButton = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE)
			val negativeButton = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE)

			// Set both buttons to white
			val whiteColor = Color.WHITE
			positiveButton?.setTextColor(whiteColor)
			negativeButton?.setTextColor(whiteColor)

			// Set padding for buttons with more vertical padding
			val buttonPadding = (12 * applicationContext.resources.displayMetrics.density).toInt()
			val buttonPaddingVertical = (10 * applicationContext.resources.displayMetrics.density).toInt()
			positiveButton?.setPadding(buttonPadding, buttonPaddingVertical, buttonPadding, buttonPaddingVertical)
			negativeButton?.setPadding(buttonPadding, buttonPaddingVertical, buttonPadding, buttonPaddingVertical)

			// Add margin between buttons
			val buttonMargin = (8 * resources.displayMetrics.density).toInt()
			(positiveButton?.layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd = buttonMargin / 2
			(negativeButton?.layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart = buttonMargin / 2

			// Center the buttons in their container
			(negativeButton?.parent as? LinearLayout)?.apply {
				gravity = Gravity.CENTER_HORIZONTAL
				orientation = LinearLayout.HORIZONTAL
			}

			// Ensure buttons are focusable
			positiveButton?.isFocusable = true
			negativeButton?.isFocusable = true

			// Request focus on the negative button by default
			negativeButton?.requestFocus()
		} catch (e: Exception) {
			Timber.e(e, "Error styling exit dialog")
		}
	}

	/**
	 * The exit question in the dialog of the look's theme (AlertDialogTheme with the dialog* attributes): its
	 * colours, corners and buttons, focused on No.
	 */
	private fun showLookExitConfirmation() {
		val alertDialog = AlertDialog.Builder(this, R.style.AlertDialogTheme)
			.setMessage(R.string.exit_app_message)
			.setPositiveButton(R.string.yes) { _, _ ->
				// Force close the app completely
				finishAffinity()
				android.os.Process.killProcess(android.os.Process.myPid())
				System.exit(0)
			}
			.setNegativeButton(R.string.no) { dialog, _ -> dialog.dismiss() }
			.setCancelable(true)
			.create()

		val displayMetrics = resources.displayMetrics
		val screenWidth = min(displayMetrics.widthPixels, displayMetrics.heightPixels)
		alertDialog.show()
		alertDialog.window?.setLayout((screenWidth * 0.5).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)

		alertDialog.findViewById<android.widget.TextView>(android.R.id.message)?.apply {
			gravity = Gravity.CENTER
			textSize = 16f
		}

		val spacing = (8 * displayMetrics.density).toInt()
		val positiveButton = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE)
		val negativeButton = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE)
		(positiveButton?.layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart = spacing
		negativeButton?.requestFocus()
	}

	private fun handleOnBackPressed() {
		if (supportFragmentManager.backStackEntryCount > 0) {
			supportFragmentManager.popBackStack()
		} else {
			showExitConfirmation()
		}
	}
}
