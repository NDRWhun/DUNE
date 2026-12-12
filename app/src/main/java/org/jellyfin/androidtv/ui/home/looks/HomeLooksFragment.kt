package org.jellyfin.androidtv.ui.home.looks

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.ImageLoader
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.ember.EmberHome
import org.jellyfin.androidtv.ui.home.looks.lumina.LuminaHome
import org.jellyfin.androidtv.ui.home.looks.nocturne.NocturneHome
import org.jellyfin.androidtv.ui.home.looks.shared.CoilLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksState
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLooksViewModel
import org.jellyfin.androidtv.ui.home.looks.shared.LocalLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.LookLibrary
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItemSelectAction
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncher
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.ui.preference.PreferencesActivity
import org.jellyfin.androidtv.ui.startup.StartupActivity
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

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

	private val homeStyle = mutableStateOf(HomeStyle.EMBER)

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
				CompositionLocalProvider(LocalLookImageSource provides imageSource) {
					HomeLook(style = homeStyle.value, state = state, actions = actions)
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
	}

	override fun onPause() {
		super.onPause()
		backgroundService.unblockAllBackgrounds()
	}

	override fun onStop() {
		super.onStop()
		viewModel.stop()
	}

	private val actions = object : HomeLookActions {
		override fun openItem(item: LookItem) = launch(item, BaseRowItemSelectAction.ShowDetails)
		override fun playItem(item: LookItem) = launch(item, BaseRowItemSelectAction.Play)

		override fun openLibrary(library: LookLibrary) {
			viewModel.baseItem(library.id)?.let(itemLauncher::launchUserView)
		}

		override fun loadLibrary(library: LookLibrary) = viewModel.loadLibrary(library)
		override fun openSearch() = navigationRepository.navigate(Destinations.search())
		override fun openFavorites() = navigationRepository.navigate(Destinations.favorites)
		override fun openLiveTv() = navigationRepository.navigate(Destinations.liveTvGuide)

		override fun openSettings() {
			// Settings can change what the home screen shows, reload everything when coming back
			viewModel.invalidate()
			startActivity(Intent(requireContext(), PreferencesActivity::class.java))
		}

		override fun switchUser() {
			mediaManager.clearAudioQueue()
			sessionRepository.destroyCurrentSession()

			val selectUserIntent = Intent(activity, StartupActivity::class.java)
			selectUserIntent.putExtra(StartupActivity.EXTRA_HIDE_SPLASH, true)
			selectUserIntent.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)

			activity?.startActivity(selectUserIntent)
			activity?.finishAfterTransition()
		}

		override fun retry() = viewModel.retry()
	}

	private fun launch(item: LookItem, selectAction: BaseRowItemSelectAction) {
		val baseItem = viewModel.baseItem(item.id)
		if (baseItem == null) {
			navigationRepository.navigate(Destinations.itemDetails(item.id))
		} else {
			itemLauncher.launch(BaseItemDtoBaseRowItem(baseItem, selectAction = selectAction), null, requireContext())
		}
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
