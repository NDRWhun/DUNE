package org.jellyfin.androidtv.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.home.looks.ember.EmberSettings
import org.jellyfin.androidtv.ui.home.looks.lumina.LuminaSettings
import org.jellyfin.androidtv.ui.home.looks.nocturne.NocturneSettings

/**
 * The settings in the look of [SettingsUiState.look]. Each look draws them in its own style from the same state.
 */
@Composable
internal fun LookSettings(
	state: SettingsUiState,
	actions: SettingsActions,
	modifier: Modifier = Modifier,
) {
	when (state.look) {
		HomeStyle.EMBER -> EmberSettings(state, actions, modifier)
		HomeStyle.LUMINA -> LuminaSettings(state, actions, modifier)
		HomeStyle.NOCTURNE -> NocturneSettings(state, actions, modifier)
		// The settings never show in Classic (it keeps the old screens), the look they were opened from shows instead
		HomeStyle.CLASSIC -> EmberSettings(state, actions, modifier)
	}
}

/**
 * The icon of [category] in [look]: `<look>_settings_<id>`, a white 24 dp vector each look draws at its own size.
 */
@DrawableRes
internal fun settingsIcon(look: HomeStyle, category: SettingsCategory): Int = when (look) {
	HomeStyle.EMBER, HomeStyle.CLASSIC -> emberSettingsIcon(category)
	HomeStyle.LUMINA -> luminaSettingsIcon(category)
	HomeStyle.NOCTURNE -> nocturneSettingsIcon(category)
}

@DrawableRes
private fun emberSettingsIcon(category: SettingsCategory): Int = when (category) {
	SettingsCategory.PROFILE -> R.drawable.ember_settings_profile
	SettingsCategory.HOME -> R.drawable.ember_settings_home
	SettingsCategory.PLAYBACK -> R.drawable.ember_settings_playback
	SettingsCategory.SUBTITLES -> R.drawable.ember_settings_subtitles
	SettingsCategory.AUDIO -> R.drawable.ember_settings_audio
	SettingsCategory.APPEARANCE -> R.drawable.ember_settings_appearance
	SettingsCategory.LIBRARIES -> R.drawable.ember_settings_libraries
	SettingsCategory.SCREENSAVER -> R.drawable.ember_settings_screensaver
	SettingsCategory.ACCOUNT -> R.drawable.ember_settings_account
	SettingsCategory.ADVANCED -> R.drawable.ember_settings_advanced
	SettingsCategory.ABOUT -> R.drawable.ember_settings_about
}

@DrawableRes
private fun nocturneSettingsIcon(category: SettingsCategory): Int = when (category) {
	SettingsCategory.PROFILE -> R.drawable.nocturne_settings_profile
	SettingsCategory.HOME -> R.drawable.nocturne_settings_home
	SettingsCategory.PLAYBACK -> R.drawable.nocturne_settings_playback
	SettingsCategory.SUBTITLES -> R.drawable.nocturne_settings_subtitles
	SettingsCategory.AUDIO -> R.drawable.nocturne_settings_audio
	SettingsCategory.APPEARANCE -> R.drawable.nocturne_settings_appearance
	SettingsCategory.LIBRARIES -> R.drawable.nocturne_settings_libraries
	SettingsCategory.SCREENSAVER -> R.drawable.nocturne_settings_screensaver
	SettingsCategory.ACCOUNT -> R.drawable.nocturne_settings_account
	SettingsCategory.ADVANCED -> R.drawable.nocturne_settings_advanced
	SettingsCategory.ABOUT -> R.drawable.nocturne_settings_about
}

@DrawableRes
private fun luminaSettingsIcon(category: SettingsCategory): Int = when (category) {
	SettingsCategory.PROFILE -> R.drawable.lumina_settings_profile
	SettingsCategory.HOME -> R.drawable.lumina_settings_home
	SettingsCategory.PLAYBACK -> R.drawable.lumina_settings_playback
	SettingsCategory.SUBTITLES -> R.drawable.lumina_settings_subtitles
	SettingsCategory.AUDIO -> R.drawable.lumina_settings_audio
	SettingsCategory.APPEARANCE -> R.drawable.lumina_settings_appearance
	SettingsCategory.LIBRARIES -> R.drawable.lumina_settings_libraries
	SettingsCategory.SCREENSAVER -> R.drawable.lumina_settings_screensaver
	SettingsCategory.ACCOUNT -> R.drawable.lumina_settings_account
	SettingsCategory.ADVANCED -> R.drawable.lumina_settings_advanced
	SettingsCategory.ABOUT -> R.drawable.lumina_settings_about
}
