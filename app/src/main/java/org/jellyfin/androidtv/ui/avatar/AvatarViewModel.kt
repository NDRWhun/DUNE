package org.jellyfin.androidtv.ui.avatar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.ui.home.looks.shared.IllustratedAvatar
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.home.looks.shared.toLookUser
import timber.log.Timber

/**
 * What the avatar picker is doing.
 */
internal enum class AvatarStatus {
	/**
	 * Waiting for the user to pick an avatar.
	 */
	READY,

	/**
	 * Saving the picked avatar on the server.
	 */
	SAVING,

	/**
	 * Saved: the picker closes.
	 */
	SAVED,

	/**
	 * The server didn't save it. The picker says so, and the user can pick again.
	 */
	FAILED,
}

/**
 * The avatar picker's state: the signed-in user with their current picture, and the saving of a new one.
 */
internal class AvatarViewModel(
	private val repository: AvatarRepository,
	userRepository: UserRepository,
) : ViewModel() {
	val user: StateFlow<LookUser?> = userRepository.currentUser
		.map { it?.toLookUser() }
		.stateIn(viewModelScope, SharingStarted.Eagerly, userRepository.currentUser.value?.toLookUser())

	private val _status = MutableStateFlow(AvatarStatus.READY)
	val status: StateFlow<AvatarStatus> = _status.asStateFlow()

	fun setAvatar(avatar: IllustratedAvatar) = save { repository.setAvatar(avatar) }

	fun removeAvatar() = save { repository.removeAvatar() }

	/**
	 * Runs [action], one at a time: the remote's OK button can be pressed again while it runs.
	 */
	private fun save(action: suspend () -> Unit) {
		if (_status.value == AvatarStatus.SAVING || _status.value == AvatarStatus.SAVED) return

		_status.value = AvatarStatus.SAVING
		viewModelScope.launch {
			_status.value = try {
				action()
				AvatarStatus.SAVED
			} catch (err: CancellationException) {
				throw err
			} catch (@Suppress("TooGenericExceptionCaught") err: Exception) {
				Timber.w(err, "Unable to save the avatar")
				AvatarStatus.FAILED
			}
		}
	}
}
