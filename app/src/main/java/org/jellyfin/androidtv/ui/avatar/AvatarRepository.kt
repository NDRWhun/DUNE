package org.jellyfin.androidtv.ui.avatar

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.ui.home.looks.shared.IllustratedAvatar
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.model.FileInfo
import java.util.UUID
import kotlin.io.encoding.Base64

/**
 * Saves the user's avatar as their profile picture on the server, so every app and every TV they sign in on shows
 * it, and keeps the signed-in user ([UserRepository]) up to date with it.
 */
internal class AvatarRepository(
	private val context: Context,
	private val api: ApiClient,
	private val userRepository: UserRepository,
) {
	/**
	 * Makes [avatar] the user's picture.
	 */
	suspend fun setAvatar(avatar: IllustratedAvatar) = withContext(Dispatchers.IO) {
		val image = context.resources.openRawResource(avatar.drawable).use { it.readBytes() }
		api.setUserImage(currentUserId(), image, AVATAR_MEDIA_TYPE)
		refreshUser()
	}

	/**
	 * Removes the user's picture, so the looks show the user's illustrated avatar again.
	 */
	suspend fun removeAvatar() = withContext(Dispatchers.IO) {
		api.imageApi.deleteUserImage(currentUserId())
		refreshUser()
	}

	private fun currentUserId(): UUID = checkNotNull(userRepository.currentUser.value) { "No user is signed in" }.id

	private suspend fun refreshUser() {
		val user by api.userApi.getCurrentUser()
		userRepository.updateCurrentUser(user)
	}

	private companion object {
		/**
		 * The illustrated avatars are WebP images.
		 */
		const val AVATAR_MEDIA_TYPE = "image/webp"
	}
}

/**
 * Uploads [image] as the profile picture of the user [userId]. The server reads an upload as base64 text, while the
 * SDK sends the bytes as they are, so they are encoded here.
 *
 * @param mediaType the type of the image, like image/png. The server takes the file extension from it.
 */
suspend fun ApiClient.setUserImage(userId: UUID, image: ByteArray, mediaType: String) {
	imageApi.postUserImage(userId, FileInfo(Base64.encodeToByteArray(image), mediaType))
}
