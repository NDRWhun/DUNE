package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import org.jellyfin.androidtv.R
import java.util.UUID

/**
 * The illustrated avatars of the looks. A user without a picture on the server gets one of them (see
 * [illustratedAvatar]), and users can make one their picture with the avatar picker (see AvatarActivity). The
 * pictures are 256x256 WebP images.
 */
internal enum class IllustratedAvatar(
	@DrawableRes val drawable: Int,
	@StringRes val label: Int,
) {
	FOX(R.drawable.look_avatar_fox, R.string.avatar_fox),
	ROBOT(R.drawable.look_avatar_robot, R.string.avatar_robot),
	ASTRONAUT(R.drawable.look_avatar_astronaut, R.string.avatar_astronaut),
	CAT(R.drawable.look_avatar_cat, R.string.avatar_cat),
	OWL(R.drawable.look_avatar_owl, R.string.avatar_owl),
	GHOST(R.drawable.look_avatar_ghost, R.string.avatar_ghost),
	PANDA(R.drawable.look_avatar_panda, R.string.avatar_panda),
	OTTER(R.drawable.look_avatar_otter, R.string.avatar_otter),
	CACTUS(R.drawable.look_avatar_cactus, R.string.avatar_cactus),
}

/**
 * The illustrated avatar of a user without a picture: the same one every time for the same user.
 */
@DrawableRes
internal fun illustratedAvatar(user: UUID): Int =
	IllustratedAvatar.entries[Math.floorMod(user.hashCode(), IllustratedAvatar.entries.size)].drawable

/**
 * The user's avatar, filling the space it is given. A user without an avatar on the server, or whose avatar can't
 * load, gets an illustrated one (see [illustratedAvatar]). While the avatar loads, and without a user, nothing
 * shows: the look fills the space with its own colour.
 *
 * @param size the size the avatar shows at, to load it at that size.
 */
@Composable
internal fun LookAvatar(
	user: LookUser?,
	size: Dp,
	modifier: Modifier = Modifier,
) {
	val avatar = user?.avatar
	var failed by remember(avatar) { mutableStateOf(false) }

	Box(modifier = modifier) {
		when {
			user == null -> Unit

			avatar != null && !failed -> LookImage(
				image = avatar,
				size = DpSize(size, size),
				modifier = Modifier.fillMaxSize(),
				contentDescription = user.name,
				onError = { failed = true },
			)

			else -> Image(
				painter = painterResource(illustratedAvatar(user.id)),
				contentDescription = user.name,
				contentScale = ContentScale.Crop,
				modifier = Modifier.fillMaxSize(),
			)
		}
	}
}
