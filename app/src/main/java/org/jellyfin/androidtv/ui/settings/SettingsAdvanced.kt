package org.jellyfin.androidtv.ui.settings

import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.SystemPreferences
import org.jellyfin.androidtv.preference.TelemetryPreferences
import org.jellyfin.androidtv.preference.UserPreferences

/**
 * Settings most people never need: decoding, the Android TV home screen, storage and diagnostics.
 */
@Suppress("LongMethod")
internal fun SettingsStores.advancedPage(data: SettingsData) = categoryPage(SettingsCategory.ADVANCED) {
	val crashReports = telemetry[TelemetryPreferences.crashReportEnabled]

	section(title = res(R.string.look_settings_decoding)) {
		slider(
			binding = user.bindValue(UserPreferences.videoStartDelay).map(
				read = { delay: Long -> delay.toInt() },
				write = { delay: Int -> delay.toLong() },
			),
			title = res(R.string.video_start_delay),
			range = 0..START_DELAY_MAX step START_DELAY_STEP,
			format = ::seconds,
		)
		toggle(
			binding = user.bindValue(UserPreferences.hardwareAccelerationEnabled),
			title = res(R.string.hardware_acceleration_enabled),
			summary = res(R.string.hardware_acceleration_enabled_content),
		)
		toggle(
			binding = user.bindValue(UserPreferences.preferExoPlayerFfmpeg),
			title = res(R.string.prefer_exoplayer_ffmpeg),
			summary = res(R.string.prefer_exoplayer_ffmpeg_content),
		)
		toggle(user.bindValue(UserPreferences.pgsDirectPlay), res(R.string.preference_enable_pgs))
		toggle(
			binding = user.bindValue(UserPreferences.assDirectPlay),
			title = res(R.string.preference_enable_assDirectPlay),
			summary = res(R.string.preference_enable_assDirectPlay_description),
		)
		toggle(
			binding = user.bindValue(UserPreferences.trickPlayEnabled),
			title = res(R.string.preference_enable_trickplay),
			summary = res(R.string.enable_playback_module_description),
		)
	}

	section(title = res(R.string.look_settings_launcher)) {
		toggle(
			binding = user.bindValue(UserPreferences.launcherChannelsEnabled),
			title = res(R.string.lbl_enable_launcher_channels),
			summary = res(R.string.lbl_enable_launcher_channels_description),
		)
		toggle(
			binding = user.bindValue(UserPreferences.launcherThumbnailsEnabled),
			title = res(R.string.lbl_use_launcher_thumbnails),
			summary = res(R.string.lbl_use_launcher_thumbnails_description),
		)
		toggle(
			binding = user.bindValue(UserPreferences.seriesThumbnailsEnabled),
			title = res(R.string.lbl_use_series_thumbnails),
			summary = res(R.string.lbl_use_series_thumbnails_description),
		)
	}

	section(title = res(R.string.look_settings_storage)) {
		val cacheSize = user.bindValue(UserPreferences.diskCacheSizeMb)
		choice(
			binding = cacheSize,
			title = res(R.string.pref_disk_cache_size),
			summary = res(R.string.pref_disk_cache_size_summary),
			options = CACHE_SIZES.map { (megabytes, label) -> ChoiceOption(megabytes, res(label)) },
			pick = { megabytes ->
				if (megabytes == cacheSize.get()) {
					SettingOutcome.Done
				} else {
					// Saved right away, the image loader takes it when the app starts again
					cacheSize.set(megabytes)
					SettingOutcome.Ask(
						restartConfirmation(R.string.restart_required_message, cancel = R.string.restart_later),
						SettingsCommand.Restart,
					)
				}
			},
		)
		action(
			id = "clear_image_cache",
			title = res(R.string.clear_image_cache),
			summary = res(R.string.clear_image_cache_content, SettingText.FileSize(data.imageCacheBytes)),
			command = SettingsCommand.ClearImageCache,
		)
	}

	section(title = res(R.string.look_settings_diagnostics)) {
		toggle(
			binding = telemetry.bindValue(TelemetryPreferences.crashReportEnabled),
			title = res(R.string.pref_crash_reports),
			summary = res(R.string.pref_crash_reports_enabled),
			summaryOff = res(R.string.pref_crash_reports_disabled),
		)
		toggle(
			binding = telemetry.bindValue(TelemetryPreferences.crashReportIncludeLogs),
			title = res(R.string.pref_crash_report_logs),
			summary = res(R.string.pref_crash_report_logs_enabled),
			summaryOff = res(R.string.pref_crash_report_logs_disabled),
			enabled = crashReports,
		)
		toggle(user.bindValue(UserPreferences.debuggingEnabled), res(R.string.lbl_enable_debug), res(R.string.desc_debug))
		// The warning only shows on devices that aren't TVs
		if (!data.device.tv) toggle(system.bindValue(SystemPreferences.disableUiModeWarning), res(R.string.disable_ui_mode_warning))
		action(
			id = "report_device_profile",
			title = res(R.string.pref_report_device_profile_title),
			summary = res(R.string.pref_report_device_profile_summary),
			command = SettingsCommand.ReportDeviceProfile,
			enabled = !data.deviceProfileReported,
		)
	}
}

/**
 * The version of the app and the device, updates and the licenses.
 */
internal fun aboutPage(data: SettingsData) = categoryPage(SettingsCategory.ABOUT) {
	section {
		info("version", res(R.string.look_settings_version), raw(data.device.version))
		info("device", res(R.string.pref_device_model), raw(data.device.model))
		action("check_for_updates", res(R.string.look_settings_check_updates), SettingsCommand.CheckForUpdates)
		action("licenses", res(R.string.licenses_link), SettingsCommand.OpenLicenses)
	}
}

private const val START_DELAY_MAX = 5_000
private const val START_DELAY_STEP = 250

/**
 * The sizes of the image cache in megabytes, 0 for none.
 */
@Suppress("MagicNumber")
private val CACHE_SIZES = listOf(
	// The old label of this one is "Disable,No cache"
	0 to R.string.state_disabled,
	100 to R.string.pref_disk_cache_size_100mb,
	250 to R.string.pref_disk_cache_size_250mb,
	500 to R.string.pref_disk_cache_size_500mb,
	800 to R.string.pref_disk_cache_size_800mb,
	1024 to R.string.pref_disk_cache_size_1gb,
	1536 to R.string.pref_disk_cache_size_1_5gb,
	2048 to R.string.pref_disk_cache_size_2gb,
)
