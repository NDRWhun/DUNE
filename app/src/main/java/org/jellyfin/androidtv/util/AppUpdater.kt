package org.jellyfin.androidtv.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.text.format.Formatter
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jellyfin.androidtv.R
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Checks this fork's GitHub releases for a newer DUNE, downloads its APK and opens Android's installer for it.
 * The app has one instance (see AppModule), which lets only one update check or download run at a time.
 */
class AppUpdater(private val context: Context) {
	private val client = OkHttpClient.Builder()
		.connectTimeout(30, TimeUnit.SECONDS)
		.readTimeout(30, TimeUnit.SECONDS)
		.build()

	private val busy = AtomicBoolean(false)

	/**
	 * Runs [block] unless an update check or download is already running. Returns false, without running [block],
	 * if one is.
	 */
	suspend fun runExclusive(block: suspend () -> Unit): Boolean {
		if (!busy.compareAndSet(false, true)) return false
		try {
			block()
		} finally {
			busy.set(false)
		}
		return true
	}

	suspend fun checkForUpdates(currentVersion: String): UpdateResult = withContext(Dispatchers.IO) {
		try {
			val request = Request.Builder()
				.url(GITHUB_RELEASES_URL)
				.build()

			client.newCall(request).execute().use { response ->
				// GitHub answers 404 while no release has been published
				if (response.code == 404) return@use UpdateResult.NoUpdateAvailable
				if (!response.isSuccessful) {
					return@use UpdateResult.Error(context.getString(R.string.update_check_failed, "HTTP ${response.code}"))
				}

				val release = parseGitHubRelease(response.body?.string().orEmpty())
					?: return@use UpdateResult.Error(context.getString(R.string.update_no_apk))

				if (compareAppVersions(release.version, currentVersion) > 0) UpdateResult.UpdateAvailable(release)
				else UpdateResult.NoUpdateAvailable
			}
		} catch (e: IOException) {
			Timber.w(e, "Could not check for updates")
			UpdateResult.Error(context.getString(R.string.update_check_failed, e.message ?: e.javaClass.simpleName))
		} catch (e: IllegalArgumentException) {
			// The answer was not a release
			Timber.w(e, "Could not read the latest release")
			UpdateResult.Error(context.getString(R.string.update_check_failed, "invalid JSON"))
		}
	}

	/**
	 * Downloads the APK of [release] and checks that its size and SHA-256 match what GitHub published. [onProgress]
	 * gets the number of bytes received so far, on a background thread. Earlier downloads are deleted first, and the
	 * file is written under a temporary name until it has been checked.
	 *
	 * @throws IOException if the download fails or the file does not match the release
	 */
	suspend fun download(release: AppRelease, onProgress: (Long) -> Unit): File = withContext(Dispatchers.IO) {
		val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
			?: throw IOException(context.getString(R.string.update_no_storage))
		directory.listFiles()
			?.filter { it.name.startsWith(APK_FILE_PREFIX) }
			?.forEach { it.delete() }

		val name = APK_FILE_PREFIX + release.version.replace(unsafeFileNameCharacters, "_")
		val partFile = File(directory, "$name.apk.part")
		val apkFile = File(directory, "$name.apk")

		try {
			val sha256 = MessageDigest.getInstance("SHA-256")
			var received = 0L

			val request = Request.Builder()
				.url(release.apkUrl)
				.build()

			client.newCall(request).execute().use { response ->
				if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
				val body = response.body ?: throw IOException("Empty response")

				body.byteStream().use { input ->
					FileOutputStream(partFile).use { output ->
						val buffer = ByteArray(BUFFER_SIZE)
						while (true) {
							ensureActive()
							val count = input.read(buffer)
							if (count == -1) break

							output.write(buffer, 0, count)
							sha256.update(buffer, 0, count)
							received += count
							onProgress(received)
						}
					}
				}
			}

			if (release.apkSize > 0 && received != release.apkSize) {
				throw IOException(context.getString(
					R.string.update_download_incomplete,
					Formatter.formatFileSize(context, received),
					Formatter.formatFileSize(context, release.apkSize),
				))
			}

			val expectedSha256 = release.apkSha256
			if (expectedSha256 == null) {
				Timber.w("Release %s has no SHA-256 for its APK, so the download is not verified", release.version)
			} else if (sha256.digest().toHex() != expectedSha256) {
				throw IOException(context.getString(R.string.update_checksum_mismatch))
			}

			if (!partFile.renameTo(apkFile)) throw IOException("Could not rename ${partFile.name}")
			apkFile
		} catch (e: Exception) {
			partFile.delete()
			// A cancelled download ends with the cancellation, not with the error it may have caused
			ensureActive()
			throw e
		}
	}

	/**
	 * Opens Android's installer for [apk]. Only call this while [activity] is in the foreground: Android 10 and later
	 * block activity starts from apps in the background.
	 */
	fun install(activity: Activity, apk: File) {
		val apkUri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apk)
		val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
			setDataAndType(apkUri, APK_MIME_TYPE)
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
			addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
		}

		// Also grant read access to each app that can handle the intent
		activity.packageManager
			.queryIntentActivities(installIntent, PackageManager.MATCH_DEFAULT_ONLY)
			.forEach { activity.grantUriPermission(it.activityInfo.packageName, apkUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }

		Timber.i("Opening the installer for %s", apk.name)
		activity.startActivity(installIntent)
	}

	private fun ByteArray.toHex() = joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }

	private companion object {
		const val GITHUB_RELEASES_URL = "https://api.github.com/repos/NDRWhun/DUNE/releases/latest"
		const val APK_MIME_TYPE = "application/vnd.android.package-archive"
		const val APK_FILE_PREFIX = "DUNE_"
		const val BUFFER_SIZE = 64 * 1024
		val unsafeFileNameCharacters = Regex("[^0-9A-Za-z._-]")
	}
}
