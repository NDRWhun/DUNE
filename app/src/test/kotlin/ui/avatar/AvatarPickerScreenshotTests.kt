package org.jellyfin.androidtv.ui.avatar

import androidx.compose.ui.input.key.Key
import org.jellyfin.androidtv.ui.home.looks.shared.LookScreenshotTest
import org.jellyfin.androidtv.ui.home.looks.shared.SampleLookData
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.JellyfinImageSource
import org.jellyfin.sdk.model.api.ImageType
import org.junit.Test

class AvatarPickerScreenshotTests : LookScreenshotTest() {
	/**
	 * A user with a picture on the server. The stand-in image shows its tag.
	 */
	private val userWithPicture = SampleLookData.user.copy(
		avatar = JellyfinImage(
			item = SampleLookData.user.id,
			source = JellyfinImageSource.USER,
			type = ImageType.PRIMARY,
			tag = "Photo",
			blurHash = null,
			aspectRatio = 1f,
			index = null,
		),
	)

	/**
	 * A user without a picture: the first avatar has focus, and there is nothing to remove.
	 */
	@Test
	fun defaultState() = capture("avatar_picker") {
		AvatarPicker(SampleLookData.user, AvatarStatus.READY, onPick = {}, onRemove = {})
	}

	/**
	 * A user with a picture on the server: it shows at the top right, and the button under the avatars removes it.
	 * Focus goes down the three rows of avatars to that button.
	 */
	@Test
	fun withPicture() = capture("avatar_picker_picture", prepare = { press(Key.DirectionDown, times = 3) }) {
		AvatarPicker(userWithPicture, AvatarStatus.READY, onPick = {}, onRemove = {})
	}

	/**
	 * The second avatar was picked and is being saved: the avatars dim.
	 */
	@Test
	fun saving() = capture("avatar_picker_saving", prepare = { press(Key.DirectionRight) }) {
		AvatarPicker(SampleLookData.user, AvatarStatus.SAVING, onPick = {}, onRemove = {})
	}

	/**
	 * The server didn't save the avatar: a message says so, and another one can be picked.
	 */
	@Test
	fun failed() = capture("avatar_picker_failed") {
		AvatarPicker(SampleLookData.user, AvatarStatus.FAILED, onPick = {}, onRemove = {})
	}
}
