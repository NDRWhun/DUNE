package org.jellyfin.androidtv.util

/**
 * Represents the result of an update check.
 */
sealed class UpdateResult {
    /**
     * An update is available.
     * @property release The newer release, with its notes and APK.
     */
    data class UpdateAvailable(val release: AppRelease) : UpdateResult()

    /**
     * No update is available - the current version is up to date.
     */
    object NoUpdateAvailable : UpdateResult()

    /**
     * An error occurred while checking for updates.
     * @property message A description of the error that occurred.
     */
    data class Error(val message: String) : UpdateResult()
}
