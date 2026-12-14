package org.jellyfin.androidtv.ui.avatar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.base.ColorScheme
import org.jellyfin.androidtv.ui.base.JellyfinLookTheme
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.lookColorScheme
import org.jellyfin.androidtv.ui.base.lookFontFamily
import org.jellyfin.androidtv.ui.home.looks.ember.EMBER_FOCUS_MILLIS
import org.jellyfin.androidtv.ui.home.looks.ember.EmberDimens
import org.jellyfin.androidtv.ui.home.looks.ember.EmberPill
import org.jellyfin.androidtv.ui.home.looks.ember.drawEmberOutline
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable
import org.jellyfin.androidtv.ui.home.looks.shared.IllustratedAvatar
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookAvatar
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser

/**
 * The avatar picker: a title, the user's name and current picture, the illustrated avatars, and a button that
 * removes the picture when the user has one on the server. Picking an avatar saves it as the user's picture
 * ([onPick]). While that runs nothing else can be picked; when it fails, a message says so.
 *
 * It is in the colours and font of the look ([JellyfinTheme.look], see [JellyfinLookTheme]); the legacy Classic
 * look gets the black and white of the Ember look.
 */
@Composable
internal fun AvatarPicker(
	user: LookUser?,
	status: AvatarStatus,
	onPick: (IllustratedAvatar) -> Unit,
	onRemove: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val busy = status == AvatarStatus.SAVING || status == AvatarStatus.SAVED
	val first = remember { FocusRequester() }
	InitialFocus(first)
	val look = JellyfinTheme.look.takeUnless { it == HomeStyle.CLASSIC } ?: HomeStyle.EMBER
	val text = remember(look) { AvatarText(look) }

	Column(
		modifier = modifier
			.fillMaxSize()
			.background(text.colors.background)
			.padding(horizontal = EmberDimens.Margin, vertical = PickerPadding),
	) {
		AvatarHeader(user, text)

		Column(
			verticalArrangement = Arrangement.spacedBy(ChoiceGap),
			horizontalAlignment = Alignment.CenterHorizontally,
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = ChoicesTop)
				.graphicsLayer { alpha = if (busy) BUSY_ALPHA else 1f },
		) {
			IllustratedAvatar.entries.chunked(AVATARS_PER_ROW).forEach { row ->
				Row(horizontalArrangement = Arrangement.spacedBy(ChoiceGap)) {
					row.forEach { avatar ->
						AvatarChoice(
							avatar = avatar,
							onClick = { if (!busy) onPick(avatar) },
							modifier = if (avatar.ordinal == 0) Modifier.focusRequester(first) else Modifier,
						)
					}
				}
			}
		}

		Row(
			horizontalArrangement = Arrangement.spacedBy(FooterGap, Alignment.CenterHorizontally),
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = FooterTop)
				.height(EmberDimens.MenuPillHeight),
		) {
			if (user?.avatar != null) {
				val remove = stringResource(R.string.avatar_remove)
				if (look == HomeStyle.EMBER) EmberPill(text = remove, selected = true, onClick = { if (!busy) onRemove() })
				else AvatarButton(text = remove, style = text, onClick = { if (!busy) onRemove() })
			}

			when (status) {
				AvatarStatus.SAVING, AvatarStatus.SAVED -> Text(stringResource(R.string.avatar_saving), style = text.status)
				AvatarStatus.FAILED -> Text(stringResource(R.string.avatar_save_failed), style = text.error)
				AvatarStatus.READY -> Unit
			}
		}
	}
}

/**
 * The title and what picking does at the left, and the user's name and current picture at the right.
 */
@Composable
private fun AvatarHeader(user: LookUser?, text: AvatarText) {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier.fillMaxWidth(),
	) {
		Column(
			verticalArrangement = Arrangement.spacedBy(HeaderLineGap),
			modifier = Modifier.weight(1f),
		) {
			Text(stringResource(R.string.avatar_title), style = text.title)
			Text(stringResource(R.string.avatar_description), style = text.description)
		}

		if (user != null) {
			Row(
				horizontalArrangement = Arrangement.spacedBy(UserGap),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Text(
					text = user.name,
					style = text.user,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
				LookAvatar(
					user = user,
					size = CurrentSize,
					modifier = Modifier
						.size(CurrentSize)
						.clip(RoundedCornerShape(AvatarRadius))
						.background(text.colors.surfaceElevated),
				)
			}
		}
	}
}

/**
 * One of the illustrated avatars. It grows a little and gets the white outline when focused.
 */
@Composable
private fun AvatarChoice(
	avatar: IllustratedAvatar,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val scale by animateFloatAsState(
		targetValue = if (focused) FOCUSED_SCALE else 1f,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "avatar scale",
	)

	Image(
		painter = painterResource(avatar.drawable),
		contentDescription = stringResource(avatar.label),
		contentScale = ContentScale.Crop,
		modifier = modifier
			.size(ChoiceSize)
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
			}
			.drawWithContent {
				drawContent()
				drawEmberOutline(if (focused) 1f else 0f, AvatarRadius)
			}
			.clip(RoundedCornerShape(AvatarRadius))
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick),
	)
}

private const val AVATARS_PER_ROW = 7
private const val FOCUSED_SCALE = 1.08f
private const val BUSY_ALPHA = 0.4f

private val PickerPadding = 32.dp
private val HeaderLineGap = 4.dp
private val UserGap = 12.dp
private val CurrentSize = 56.dp
private val ChoicesTop = 28.dp
private val ChoiceSize = 96.dp
private val ChoiceGap = 16.dp
private val AvatarRadius = 8.dp
private val FooterTop = 24.dp
private val FooterGap = 24.dp

/**
 * The remove button of the looks other than Ember: a button of the look ([ColorScheme.button], white while focused)
 * with its corners.
 */
@Composable
private fun AvatarButton(
	text: String,
	style: AvatarText,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val colors = style.colors
	val background by animateColorAsState(
		targetValue = if (focused) colors.buttonFocused else colors.button,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "button",
	)
	val content by animateColorAsState(
		targetValue = if (focused) colors.onButtonFocused else colors.onButton,
		animationSpec = tween(EMBER_FOCUS_MILLIS),
		label = "button text",
	)

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.height(EmberDimens.MenuPillHeight)
			.onFocusChanged { focused = it.isFocused }
			.emberClickable(onClick)
			.background(background, RoundedCornerShape(ButtonRadius))
			.padding(horizontal = ButtonPadding),
	) {
		Text(text = text, style = style.button, color = content, maxLines = 1)
	}
}

private val ButtonRadius = 6.dp
private val ButtonPadding = 16.dp

/**
 * The colours and text styles of the picker in [look].
 */
private class AvatarText(look: HomeStyle) {
	val colors = lookColorScheme(look)
	private val font = lookFontFamily(look) ?: LookFonts.Inter

	val title = TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = colors.onBackground)
	val description = TextStyle(fontFamily = font, fontSize = 14.sp, color = colors.onBackgroundSecondary)
	val user = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.onBackground)
	val status = TextStyle(fontFamily = font, fontSize = 14.sp, color = colors.onBackgroundSecondary)
	val button = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 14.sp)

	/**
	 * A lighter red than the accent, which is hard to read as small text on black.
	 */
	val error = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Color(0xFFFF6B6B))
}
