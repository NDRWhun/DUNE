package org.jellyfin.androidtv.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.HomeLooksFragment
import org.koin.android.ext.android.inject

/**
 * The home destination. It shows the original home screen ([HomeFragment]) for the Classic home style and the
 * Compose home looks ([HomeLooksFragment]) for the others. The style is checked every time the home screen
 * shows, so a change in the settings applies when coming back.
 */
class HomeHostFragment : Fragment() {
	private val userPreferences: UserPreferences by inject()

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
		FragmentContainerView(requireContext()).apply {
			id = R.id.home_style_container
		}

	override fun onStart() {
		super.onStart()

		val classic = userPreferences[UserPreferences.homeStyle] == HomeStyle.CLASSIC
		val current = childFragmentManager.findFragmentById(R.id.home_style_container)
		val upToDate = if (classic) current is HomeFragment else current is HomeLooksFragment
		if (upToDate) return

		childFragmentManager.beginTransaction()
			.replace(R.id.home_style_container, if (classic) HomeFragment() else HomeLooksFragment())
			.commitNow()
	}
}
