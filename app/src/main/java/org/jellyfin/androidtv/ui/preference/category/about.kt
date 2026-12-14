package org.jellyfin.androidtv.ui.preference.category

import android.app.AlertDialog
import android.content.Context
import android.os.Build
import android.text.format.Formatter
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.supervisorScope
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.preference.dsl.OptionsScreen
import org.jellyfin.androidtv.ui.preference.dsl.link
import org.jellyfin.androidtv.ui.preference.screen.LicensesScreen
import org.jellyfin.androidtv.util.AppRelease
import org.jellyfin.androidtv.util.AppUpdater
import org.jellyfin.androidtv.util.UpdateResult
import org.jellyfin.androidtv.util.releaseNotesToPlainText
import org.koin.android.ext.android.get
import timber.log.Timber
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume

private val CURRENT_VERSION = BuildConfig.VERSION_NAME

fun OptionsScreen.aboutCategory(fragment: Fragment) = category {
	setTitle(R.string.pref_about_title)

	link {
		setTitle(R.string.pref_app_version)
		content = CURRENT_VERSION
		icon = R.drawable.dune_icon
	}

	action {
		setTitle(R.string.look_settings_check_updates)
		icon = R.drawable.ic_check_update
		onActivate = {
			checkForUpdates(fragment)
		}
	}

	link {
		setTitle(R.string.pref_device_model)
		content = "${Build.MANUFACTURER} ${Build.MODEL}"
		icon = R.drawable.ic_device
	}

	link {
		setTitle(R.string.licenses_link)
		setContent(R.string.licenses_link_description)
		icon = R.drawable.ic_license
		withFragment<LicensesScreen>()
	}
}

// Runs in the settings screen's lifecycle scope, so closing the settings stops the check or download
private fun checkForUpdates(fragment: Fragment) =
	checkForAppUpdates(fragment.requireActivity(), fragment.get<AppUpdater>(), fragment.lifecycleScope)

/**
 * Checks for a new version of the app and offers to download and install it. It runs in [scope], so ending the scope
 * (closing the settings) stops the check or the download.
 */
fun checkForAppUpdates(activity: FragmentActivity, updater: AppUpdater, scope: CoroutineScope) {
	scope.launch {
		try {
			val started = updater.runExclusive { checkDownloadAndInstall(activity, updater) }
			if (!started) Toast.makeText(activity, R.string.update_in_progress, Toast.LENGTH_SHORT).show()
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.e(e, "The update failed")
			activity.showError(R.string.update_failed, e)
		}
	}
}

private suspend fun checkDownloadAndInstall(activity: FragmentActivity, updater: AppUpdater) {
	Toast.makeText(activity, R.string.update_checking, Toast.LENGTH_SHORT).show()

	val release = when (val result = updater.checkForUpdates(CURRENT_VERSION)) {
		is UpdateResult.UpdateAvailable -> result.release
		is UpdateResult.NoUpdateAvailable -> {
			Toast.makeText(activity, R.string.update_no_updates, Toast.LENGTH_SHORT).show()
			return
		}
		is UpdateResult.Error -> {
			Toast.makeText(activity, result.message, Toast.LENGTH_LONG).show()
			return
		}
	}

	if (!askToInstall(activity, release)) return

	val apk = try {
		downloadWithProgress(activity, updater, release) ?: return
	} catch (e: AppUpdater.SigningKeyMismatchException) {
		Timber.w(e, "Not installing version %s", release.version)
		AlertDialog.Builder(activity)
			.setTitle(R.string.update_error_title)
			.setMessage(activity.getString(R.string.update_signing_key_mismatch, release.version))
			.setPositiveButton(R.string.lbl_ok, null)
			.show()
		return
	} catch (e: IOException) {
		Timber.w(e, "Could not download version %s", release.version)
		activity.showError(R.string.update_download_failed, e)
		return
	}

	// Android 10 and later only let DUNE open the installer while it is in the foreground. If Home was pressed during
	// the download, this waits until DUNE is back.
	activity.lifecycle.withStarted {
		try {
			updater.install(activity, apk)
		} catch (e: RuntimeException) {
			Timber.e(e, "Could not open the installer")
			activity.showError(R.string.install_error, e)
		}
	}
}

// Shows the new version with its download size and release notes. Returns true if the user chose to install it.
private suspend fun askToInstall(context: Context, release: AppRelease): Boolean = suspendCancellableCoroutine { continuation ->
	val details = listOfNotNull(
		release.apkSize.takeIf { it > 0 }?.let { context.getString(R.string.update_size, Formatter.formatFileSize(context, it)) },
		releaseNotesToPlainText(release.notes).takeIf { it.isNotEmpty() },
	).joinToString("\n\n")

	val dialog = AlertDialog.Builder(context)
		.setTitle(context.getString(R.string.update_available_message, release.version))
		.setMessage(details.ifEmpty { null })
		.setPositiveButton(R.string.update_install) { _, _ -> if (continuation.isActive) continuation.resume(true) }
		.setNegativeButton(R.string.update_later, null)
		.setOnDismissListener { if (continuation.isActive) continuation.resume(false) }
		.show()

	// Long release notes can be read with the remote: Up from the buttons moves to the text, Up and Down scroll it
	dialog.findViewById<TextView>(android.R.id.message)?.isFocusable = true
	dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()

	continuation.invokeOnCancellation { dialog.dismiss() }
}

// Downloads the update while a dialog shows the progress. Cancel and Back stop the download; this then returns null.
private suspend fun downloadWithProgress(context: Context, updater: AppUpdater, release: AppRelease): File? = supervisorScope {
	val size = release.apkSize
	val progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
		max = 100
		isIndeterminate = size <= 0
	}
	val padding = (24 * context.resources.displayMetrics.density).toInt()
	val dialog = AlertDialog.Builder(context)
		.setTitle(context.getString(R.string.update_downloading_message, release.version))
		.setMessage(downloadProgressText(context, 0, size))
		.setView(FrameLayout(context).apply {
			setPadding(padding, padding / 2, padding, padding / 2)
			addView(progressBar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
		})
		.setNegativeButton(R.string.btn_cancel, null)
		.show()

	val received = MutableStateFlow(0L)
	val download = async { updater.download(release) { received.value = it } }
	dialog.setOnDismissListener { download.cancel() }
	val progressUpdates = launch {
		received.collect { bytes ->
			dialog.setMessage(downloadProgressText(context, bytes, size))
			if (size > 0) progressBar.progress = (bytes * 100 / size).toInt()
		}
	}

	try {
		download.await()
	} catch (e: CancellationException) {
		// Stop here as well if the settings were closed
		ensureActive()
		null
	} finally {
		progressUpdates.cancel()
		dialog.setOnDismissListener(null)
		dialog.dismiss()
	}
}

private fun downloadProgressText(context: Context, received: Long, size: Long): String {
	val receivedText = Formatter.formatFileSize(context, received)
	if (size <= 0) return receivedText

	val percent = (received * 100 / size).toInt()
	return context.getString(R.string.update_download_progress, receivedText, Formatter.formatFileSize(context, size), percent)
}

private fun Context.showError(@StringRes message: Int, error: Throwable) {
	Toast.makeText(this, getString(message, error.message ?: error.javaClass.simpleName), Toast.LENGTH_LONG).show()
}
