package org.jellyfin.androidtv.ui.avatar

import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.ImageLoader
import org.jellyfin.androidtv.ui.base.JellyfinLookTheme
import org.jellyfin.androidtv.ui.home.looks.shared.CoilLookImageSource
import org.jellyfin.androidtv.ui.home.looks.shared.LocalLookImageSource
import org.jellyfin.androidtv.util.LocaleUtils
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * The avatar picker, opened from the settings and from the profile page of a home look. It closes once the
 * picked avatar is saved on the server, or with Back.
 */
class AvatarActivity : FragmentActivity() {
	private val viewModel: AvatarViewModel by viewModel()
	private val api: ApiClient by inject()
	private val imageLoader: ImageLoader by inject()

	override fun attachBaseContext(newBase: Context) {
		super.attachBaseContext(LocaleUtils.wrapContext(newBase))
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)

		val imageSource = CoilLookImageSource(applicationContext, api, imageLoader)
		setContentView(ComposeView(this).apply {
			setContent {
				val user by viewModel.user.collectAsStateWithLifecycle()
				val status by viewModel.status.collectAsStateWithLifecycle()
				LaunchedEffect(status) {
					if (status == AvatarStatus.SAVED) finish()
				}

				CompositionLocalProvider(LocalLookImageSource provides imageSource) {
					JellyfinLookTheme {
						AvatarPicker(
							user = user,
							status = status,
							onPick = viewModel::setAvatar,
							onRemove = viewModel::removeAvatar,
						)
					}
				}
			}
		})
	}
}
