package org.jellyfin.androidtv.ui.home.looks

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.datasource.HttpDataSource
import coil3.ImageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.ScreensaverViewModel
import org.jellyfin.androidtv.ui.avatar.AvatarActivity
import org.jellyfin.androidtv.ui.home.looks.ember.EmberHome
import org.jellyfin.androidtv.ui.home.looks.lumina.LuminaHome
import org.jellyfin.androidtv.ui.home.looks.nocturne.NocturneHome
import org.jellyfin.androidtv.ui.home.looks.preview.ApiLookPreviewSource
import org.jellyfin.androidtv.ui.home.looks.preview.ExoLookPreviewPlayer
import org.jellyfin.androidtv.ui.home.looks.preview.LocalLookPreviews
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreviewController
import org.jellyfin.androidtv.ui.home.looks.shared.CoilLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksViewModel
import org.jellyfin.androidtv.ui.home.looks.shared.LocalLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.home.looks.shared.lookStartPosition
import org.jellyfin.androidtv.ui.home.looks.shared.playsDirectly
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItemSelectAction
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncher
import org.jellyfin.androidtv.ui.navigation.Destination
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.ui.playback.PlaybackLauncher
import org.jellyfin.androidtv.ui.settings.LookSettingsActivity
import org.jellyfin.androidtv.ui.startup.StartupActivity
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.androidtv.util.apiclient.Response
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel
import timber.log.Timber
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The home screen for the Ember, Lumina and Nocturne home styles. It loads the shared [HomeLooksState] and
 * shows the look of the selected style. Opening, playing and navigating go through the existing screens.
 */
class HomeLooksFragment : Fragment() {
	private val viewModel: HomeLooksViewModel by viewModel()
	private val userPreferences: UserPreferences by inject()
	private val navigationRepository: NavigationRepository by inject()
	private val itemLauncher: ItemLauncher by inject()
	private val backgroundService: BackgroundService by inject()
	private val mediaManager: MediaManager by inject()
	private val sessionRepository: SessionRepository by inject()
	private val api: ApiClient by inject()
	private val imageLoader: ImageLoader by inject()
	private val playbackHelper: PlaybackHelper by inject()
	private val playbackLauncher: PlaybackLauncher by inject()
	private val dataSourceFactory: HttpDataSource.Factory by inject()
	private val screensaverViewModel: ScreensaverViewModel by activityViewModel()

	private val homeStyle = mutableStateOf(HomeStyle.EMBER)
	private var playJob: Job? = null

	/**
	 * The video previews while the home screen is in front and they are on, see [UserPreferences.lookVideoPreviews].
	 */
	private val previews = mutableStateOf<LookPreviewController?>(null)

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
		// Set before the first composition, so it doesn't start with the wrong look
		homeStyle.value = userPreferences[UserPreferences.homeStyle]
		val imageSource = CoilLookImageSource(requireContext().applicationContext, api, imageLoader)

		return ComposeView(requireContext()).apply {
			// With an id the saveable state (scroll positions) survives leaving the home screen
			id = R.id.home_looks_compose
			setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
			setContent {
				val state by viewModel.state.collectAsStateWithLifecycle()
				CompositionLocalProvider(
					LocalLookImageSource provides imageSource,
					LocalLookPreviews provides previews.value,
				) {
					HomeLook(
						style = homeStyle.value,
						state = state,
						actions = actions,
						modifier = Modifier.onPreviewKeyEvent(::onPreviewKey),
					)
				}
			}
		}
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)

		// The in-app screensaver shows over the home screen without pausing it
		viewLifecycleOwner.lifecycleScope.launch {
			viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
				screensaverViewModel.visible.collect { visible ->
					if (visible) previews.value?.hold()
				}
			}
		}
	}

	override fun onStart() {
		super.onStart()
		homeStyle.value = userPreferences[UserPreferences.homeStyle]
		viewModel.start()
	}

	override fun onResume() {
		super.onResume()
		// The looks draw their own backgrounds
		backgroundService.blockAllBackgrounds()

		if (userPreferences[UserPreferences.lookVideoPreviews]) {
			val context = requireContext().applicationContext
			val sound = userPreferences[UserPreferences.lookPreviewSound]
			val volume = if (sound) userPreferences[UserPreferences.lookPreviewVolume].coerceIn(0, 100) / 100f else 0f
			previews.value = LookPreviewController(
				scope = lifecycleScope,
				source = ApiLookPreviewSource(api, audioChannels = if (sound) 2 else 1),
				memory = viewModel.previewMemory,
				createPlayer = { ExoLookPreviewPlayer(context, dataSourceFactory, volume) },
			)
		}
	}

	override fun onPause() {
		super.onPause()
		backgroundService.unblockAllBackgrounds()

		// Frees the player and its decoder for the screen that opens
		previews.value?.close()
		previews.value = null
	}

	/**
	 * Every key press keeps the previews going, Back stops the one that plays.
	 */
	private fun onPreviewKey(event: KeyEvent): Boolean {
		if (event.type == KeyEventType.KeyDown) previews.value?.onKey(back = event.key == Key.Back)
		return false
	}

	/**
	 * Stops the preview before another screen opens, so the player there gets the video decoder.
	 */
	private fun stopPreview() {
		previews.value?.stopNow()
	}

	override fun onStop() {
		super.onStop()
		viewModel.stop()
	}

	@Suppress("TooManyFunctions")
	private val actions = object : HomeLookActions {
		override fun openItem(item: LookItem) = launch(item, BaseRowItemSelectAction.ShowDetails)

		override fun playItem(item: LookItem) {
			if (!item.playsDirectly) return openItem(item)
			// Ignore a second press while the first one is still getting the item
			if (playJob?.isActive == true) return
			stopPreview()
			playJob = viewLifecycleOwner.lifecycleScope.launch { play(item) }
		}

		override fun setFavorite(item: LookItem, favorite: Boolean) {
			val context = requireContext()
			viewLifecycleOwner.lifecycleScope.launch {
				if (!viewModel.setFavorite(item, favorite)) {
					Toast.makeText(context, R.string.home_looks_favorite_error, Toast.LENGTH_LONG).show()
				}
			}
		}

		override fun openLibrary(library: LookLibrary) {
			stopPreview()
			viewModel.baseItem(library.id)?.let(itemLauncher::launchUserView)
		}

		override fun loadLibrary(library: LookLibrary) = viewModel.loadLibrary(library)
		override fun openSearch() = navigate(Destinations.search())
		override fun openFavorites() = navigate(Destinations.favorites)
		override fun openLiveTv() = navigate(Destinations.liveTvGuide)

		override fun openSettings() {
			stopPreview()
			// Settings can change what the home screen shows, reload everything when coming back
			viewModel.invalidate()
			startActivity(
				Intent(requireContext(), LookSettingsActivity::class.java)
					.putExtra(LookSettingsActivity.EXTRA_LOOK, homeStyle.value.name),
			)
		}

		override fun switchUser() {
			stopPreview()
			mediaManager.clearAudioQueue()
			sessionRepository.destroyCurrentSession()

			val selectUserIntent = Intent(activity, StartupActivity::class.java)
			selectUserIntent.putExtra(StartupActivity.EXTRA_HIDE_SPLASH, true)
			selectUserIntent.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)

			activity?.startActivity(selectUserIntent)
			activity?.finishAfterTransition()
		}

		// The picker updates the signed-in user, and the look takes the new picture from it when it shows again
		override fun changeAvatar() {
			stopPreview()
			startActivity(Intent(requireContext(), AvatarActivity::class.java))
		}

		override fun retry() = viewModel.retry()
	}

	private fun navigate(destination: Destination) {
		stopPreview()
		navigationRepository.navigate(destination)
	}

	private fun launch(item: LookItem, selectAction: BaseRowItemSelectAction) {
		stopPreview()
		val baseItem = viewModel.baseItem(item.id)
		if (baseItem == null) {
			navigationRepository.navigate(Destinations.itemDetails(item.id))
		} else {
			itemLauncher.launch(BaseItemDtoBaseRowItem(baseItem, selectAction = selectAction), null, requireContext())
		}
	}

	/**
	 * Plays an item from where it was left, like the Resume button of the details screen. A series or season
	 * plays its first episode that wasn't watched yet, or shows its details when there is none.
	 */
	private suspend fun play(item: LookItem) {
		val context = requireContext()
		try {
			val playable = viewModel.itemToPlay(item.id)
			if (playable == null) {
				launch(item, BaseRowItemSelectAction.ShowDetails)
				return
			}

			val position = lookStartPosition(playable, userPreferences[UserPreferences.resumeSubtractDuration])
			// Intros only play before a movie that starts from the beginning
			val allowIntros = position == 0 && playable.type == BaseItemKind.MOVIE
			val items = itemsToPlay(context, playable, allowIntros)
			if (items.isEmpty()) {
				Toast.makeText(context, R.string.msg_no_playable_items, Toast.LENGTH_LONG).show()
			} else {
				playbackLauncher.launch(context, items, position)
			}
		} catch (err: CancellationException) {
			throw err
		} catch (@Suppress("TooGenericExceptionCaught") err: Exception) {
			Timber.w(err, "Unable to play %s", item.name)
			Toast.makeText(context, R.string.msg_video_playback_error, Toast.LENGTH_LONG).show()
		}
	}

	/**
	 * The items to play for [item] (the next episodes, the parts of a movie, intros), from the playback helper.
	 */
	@Suppress("DEPRECATION") // The playback helper only offers a callback
	private suspend fun itemsToPlay(context: Context, item: BaseItemDto, allowIntros: Boolean): List<BaseItemDto> =
		suspendCancellableCoroutine { continuation ->
			playbackHelper.getItemsToPlay(context, item, allowIntros, false, object : Response<List<BaseItemDto>>() {
				override fun onResponse(response: List<BaseItemDto>) = continuation.resume(response)
				override fun onError(exception: Exception) = continuation.resumeWithException(exception)
			})
		}
}

/**
 * Shows the look of a home style.
 */
@Composable
fun HomeLook(
	style: HomeStyle,
	state: HomeLooksState,
	actions: HomeLookActions,
	modifier: Modifier = Modifier,
) = when (style) {
	HomeStyle.EMBER -> EmberHome(state, actions, modifier)
	HomeStyle.LUMINA -> LuminaHome(state, actions, modifier)
	HomeStyle.NOCTURNE -> NocturneHome(state, actions, modifier)
	// The original home screen is not a look, HomeHostFragment shows it instead
	HomeStyle.CLASSIC -> Unit
}
