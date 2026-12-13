package org.jellyfin.androidtv.data.service

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import coil3.ImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.androidtv.util.apiclient.parentBackdropImages
import org.jellyfin.androidtv.util.ImageHelper
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.model.api.BaseItemDto
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class BackgroundService(
	private val context: Context,
	private val jellyfin: Jellyfin,
	private val api: ApiClient,
	private val userPreferences: UserPreferences,
	private val imageLoader: ImageLoader,
	private val imageHelper: ImageHelper,
) {
	companion object {
		val SLIDESHOW_DURATION = 30.seconds
		val TRANSITION_DURATION = 800.milliseconds

		/**
		 * How long an item has to stay selected before its backdrops are loaded. Moving focus along a row selects every
		 * item on the way, and their backdrops would otherwise all be downloaded and decoded.
		 */
		val SELECTION_DELAY = 200.milliseconds
	}

	// Async
	private val scope = MainScope()
	private var loadBackgroundsJob: Job? = null
	private var updateBackgroundTimerJob: Job? = null
	private var lastBackgroundTimerUpdate = 0L

	// Current background data: the backdrop URLs of the slideshow and the one backdrop loaded from them. The next
	// backdrop is only loaded when the slideshow reaches it, so a single backdrop is kept in memory.
	private var _backgroundUrls = emptyList<String>()
	private var _background: LoadedBackground? = null
	private var shownBackground: LoadedBackground? = null
	private var _currentBackground = MutableStateFlow<ImageBitmap?>(null)
	private var _enabled = MutableStateFlow(true)
	private var _preventLoginBackgroundOverride = MutableStateFlow(false)
	private var _blockAllBackgrounds = MutableStateFlow(false)
	val currentBackground get() = _currentBackground.asStateFlow()
	val enabled get() = _enabled.asStateFlow()
	val blockAllBackgrounds get() = _blockAllBackgrounds.asStateFlow()
	private var _fadingIntensity = MutableStateFlow(0.7f)
	val backdropFadingIntensity get() = _fadingIntensity.asStateFlow()
	private var _dynamicColors = MutableStateFlow(true)
	val backdropDynamicColors get() = _dynamicColors.asStateFlow()

	// True while a video preview plays where the backdrop shows: the backdrop fades out, so it doesn't show through
	// the faded edges of the video
	private val _backdropHidden = MutableStateFlow(false)
	val backdropHidden get() = _backdropHidden.asStateFlow()

	/**
	 * Fades the backdrop out while [hidden], for a video preview that plays in its place, and back in after.
	 */
	fun hideBackdrop(hidden: Boolean) {
		_backdropHidden.value = hidden
	}

	// Backdrops are loaded at most at the size of the screen in pixels
	private val screenWidth get() = context.resources.displayMetrics.widthPixels
	private val screenHeight get() = context.resources.displayMetrics.heightPixels

	/**
	 * A backdrop loaded from [url].
	 */
	private class LoadedBackground(val url: String, val image: ImageBitmap)

	/**
	 * Use splashscreen from [server] as background.
	 */
	fun setBackground(server: Server) {
		if (_blockAllBackgrounds.value) return

		// Check if item is set and backgrounds are enabled
		if (!userPreferences[UserPreferences.backdropEnabled] || _preventLoginBackgroundOverride.value)
			return clearBackgrounds()

		// Check if splashscreen is enabled in (cached) branding options
		if (!server.splashscreenEnabled)
			return clearBackgrounds()

		// Reset dimming and fading for login screen
		_fadingIntensity.value = 0f

		// Manually grab the backdrop URL
		val api = jellyfin.createApi(baseUrl = server.address)
		val splashscreenUrl = api.imageApi.getSplashscreenUrl()

		loadBackgrounds(setOf(splashscreenUrl))
	}


	/**
	 * Use all available backdrops from [baseItem] as background.
	 * For Media Folders, use primary image as backdrop if no backdrops are available.
	 */
	fun setBackground(baseItem: BaseItemDto?) {
		if (_blockAllBackgrounds.value) return

		// Check if item is set and backgrounds are enabled
		if (baseItem == null || !userPreferences[UserPreferences.backdropEnabled])
			return clearBackgrounds()

		_fadingIntensity.value = userPreferences[UserPreferences.backdropFadingIntensity]

		// Get all backdrop URLs, scaled down by the server to fit the screen
		val backdropUrls = (baseItem.itemBackdropImages + baseItem.parentBackdropImages)
			.map { it.getUrl(api, maxWidth = screenWidth, maxHeight = screenHeight) }
			.toMutableSet()

		// If no backdrops are available, use the primary image as fallback
		if (backdropUrls.isEmpty()) {
			val primaryImageUrl = imageHelper.getPrimaryImageUrl(
				item = baseItem,
				width = screenWidth,
				height = screenHeight
			)

			if (primaryImageUrl != null) {
				backdropUrls.add(primaryImageUrl)
			}
		}

		// Items are selected while focus moves over them: only load the backdrops of an item that stays selected
		loadBackgrounds(backdropUrls, SELECTION_DELAY)
	}

	private fun loadBackgrounds(backdropUrls: Set<String>, loadDelay: Duration = Duration.ZERO) {
		if (backdropUrls.isEmpty()) return clearBackgrounds()

		// Re-enable backgrounds if disabled
		_enabled.value = true

		// Cancel current loading job
		loadBackgroundsJob?.cancel()
		_backgroundUrls = backdropUrls.toList()
		loadBackgroundsJob = scope.launch {
			// Newer backgrounds and clearBackgrounds() cancel this job while it waits
			delay(loadDelay)

			// Show the first backdrop, the others are loaded when the slideshow reaches them
			if (!showFirstBackground(_backgroundUrls)) {
				// None of the backdrops loaded
				_background = null
				update()
			}
		}
	}

	/**
	 * Load the first backdrop of [urls] that loads, and show it. Backdrops that fail to load are left out of the
	 * slideshow. Returns false when none of them loaded.
	 *
	 * This runs on the main thread, where newer loads and clearBackgrounds() cancel the job: a job that is cancelled
	 * while a backdrop loads stops when it gets back here, instead of replacing newer backgrounds.
	 */
	private suspend fun showFirstBackground(urls: List<String>): Boolean {
		for (url in urls) {
			val image = loadBackground(url)
			if (image == null) {
				_backgroundUrls = _backgroundUrls - url
				continue
			}

			_background = LoadedBackground(url, image)
			update()
			return true
		}

		return false
	}

	/**
	 * Load the backdrop at [url], decoded at most at the size of the screen. Returns null when it fails to load.
	 */
	private suspend fun loadBackground(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
		try {
			imageLoader.execute(
				request = ImageRequest.Builder(context)
					.data(url)
					.size(screenWidth, screenHeight)
					.scale(Scale.FIT)
					// Smaller images are drawn scaled up anyway, don't enlarge them in memory
					.precision(Precision.INEXACT)
					.build()
			).image?.toBitmap()?.asImageBitmap()
		} catch (e: CancellationException) {
			// Newer backgrounds were requested or they were cleared: stop instead of replacing them
			throw e
		} catch (e: Exception) {
			null
		}
	}

	/**
	 * Load the next backdrop of the slideshow and show it.
	 */
	private fun showNextBackground() {
		// The backdrops of a newly selected item are loading, they start a new slideshow
		if (loadBackgroundsJob?.isActive == true) return

		// Don't load backdrops nobody sees: wait for the next turn while backgrounds are disabled (during playback) or
		// blocked, or while the app is in the background
		val appStarted = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
		if (!_enabled.value || _blockAllBackgrounds.value || !appStarted) return setTimer()

		val current = _background ?: return
		val currentIndex = _backgroundUrls.indexOf(current.url)
		if (currentIndex == -1) return

		// The other backdrops, in slideshow order after the current one. When none of them loads they are all left
		// out, and the current backdrop stays without a slideshow.
		val nextUrls = _backgroundUrls.drop(currentIndex + 1) + _backgroundUrls.take(currentIndex)
		loadBackgroundsJob = scope.launch {
			showFirstBackground(nextUrls)
		}
	}

	/**
	 * Decode a copy of [background], at most [size] pixels wide and high, from the image cache on disk. The backdrop
	 * itself is decoded into graphics memory, where it can only be read by copying all of it; the pixels of this copy
	 * can be read directly, for example to pick colours from it. Returns null when [background] is no longer shown or
	 * its file isn't cached on disk.
	 */
	suspend fun loadSmallCopy(background: ImageBitmap, size: Int): Bitmap? {
		val url = withContext(Dispatchers.Main.immediate) {
			shownBackground?.takeIf { it.image === background }?.url
		} ?: return null

		return withContext(Dispatchers.IO) {
			try {
				imageLoader.execute(
					request = ImageRequest.Builder(context)
						.data(url)
						.size(size)
						.scale(Scale.FIT)
						.precision(Precision.INEXACT)
						// A software bitmap, which can be read pixel by pixel
						.allowHardware(false)
						// Only decode the file the backdrop was loaded from, never download it again
						.networkCachePolicy(CachePolicy.DISABLED)
						// Don't keep the copy, and don't replace the backdrop with it in the memory cache
						.memoryCachePolicy(CachePolicy.DISABLED)
						.build()
				).image?.toBitmap()
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				null
			}
		}
	}

	fun clearBackgrounds() {
		_preventLoginBackgroundOverride.value = false
		loadBackgroundsJob?.cancel()
		_backgroundUrls = emptyList()

		// Re-enable backgrounds if disabled
		_enabled.value = true

		if (_background == null) return

		_background = null
		update()
	}

	/**
	 * Disable the showing of backgrounds until any function manipulating the backgrounds is called.
	 */
	fun disable() {
		_enabled.value = false
	}

	/**
	 * Prevent background override for login screens
	 */
	fun preventLoginBackgroundOverride() {
		_preventLoginBackgroundOverride.value = true
	}

	/**
	 * Allow background override for login screens
	 */
	fun allowLoginBackgroundOverride() {
		_preventLoginBackgroundOverride.value = false
	}

	fun blockAllBackgrounds() {
		_blockAllBackgrounds.value = true
		clearBackgrounds() // Clear any existing backgrounds
	}

	fun blockAllBackgroundsSilent() {
		_blockAllBackgrounds.value = true
	}

	fun unblockAllBackgrounds() {
		_blockAllBackgrounds.value = false
	}

	internal fun update() {
		val now = Instant.now().toEpochMilli()
		if (lastBackgroundTimerUpdate > now - TRANSITION_DURATION.inWholeMilliseconds)
			return setTimer((lastBackgroundTimerUpdate - now).milliseconds + TRANSITION_DURATION, false)

		lastBackgroundTimerUpdate = now

		// Set background
		shownBackground = _background
		_currentBackground.value = shownBackground?.image

		// Set timer for next background
		if (_background != null && _backgroundUrls.size > 1) setTimer()
		else updateBackgroundTimerJob?.cancel()
	}

	private fun setTimer(updateDelay: Duration = SLIDESHOW_DURATION, showNext: Boolean = true) {
		updateBackgroundTimerJob?.cancel()
		updateBackgroundTimerJob = scope.launch {
			delay(updateDelay)

			if (showNext) showNextBackground()
			else update()
		}
	}
}
