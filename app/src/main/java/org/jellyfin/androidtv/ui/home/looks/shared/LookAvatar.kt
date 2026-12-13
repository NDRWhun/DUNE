package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.annotation.DrawableRes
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
 * The illustrated avatars of the looks, for users without an avatar of their own.
 */
private val IllustratedAvatars = intArrayOf(
	R.drawable.look_avatar_fox,
	R.drawable.look_avatar_robot,
	R.drawable.look_avatar_astronaut,
	R.drawable.look_avatar_cat,
	R.drawable.look_avatar_owl,
	R.drawable.look_avatar_ghost,
	R.drawable.look_avatar_panda,
	R.drawable.look_avatar_otter,
	R.drawable.look_avatar_cactus,
)

/**
 * The illustrated avatar of a user: the same one every time for the same user.
 */
@DrawableRes
internal fun illustratedAvatar(user: UUID): Int =
	IllustratedAvatars[Math.floorMod(user.hashCode(), IllustratedAvatars.size)]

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
