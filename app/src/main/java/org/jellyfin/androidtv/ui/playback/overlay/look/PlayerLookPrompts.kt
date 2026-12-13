package org.jellyfin.androidtv.ui.playback.overlay.look

import android.widget.ImageView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.preference.constant.NEXTUP_TIMER_DISABLED
import org.jellyfin.androidtv.ui.background.AppBackground
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.composable.FixedMotionDurationScale
import org.jellyfin.androidtv.ui.home.looks.ember.EmberColors
import org.jellyfin.androidtv.ui.home.looks.ember.emberClickable
import org.jellyfin.androidtv.ui.home.looks.lumina.LuminaColors
import org.jellyfin.androidtv.ui.home.looks.nocturne.NocturneColors
import org.jellyfin.androidtv.ui.home.looks.shared.InitialFocus
import org.jellyfin.androidtv.ui.home.looks.shared.LookFonts
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.compose.koinInject
import java.util.Locale

/**
 * How a look draws the screens between two videos: "Next up" and "Are you still watching?".
 */
@Immutable
private data class PlayerPromptStyle(
	val scrim: Brush,
	val label: TextStyle,
	val labelCaps: Boolean,
	val title: TextStyle,
	val thumbnailShape: Shape,
	val buttonShape: Shape,
	val buttonText: TextStyle,
	val button: Color,
	val buttonContent: Color,
	val focusedButton: Color,
	val focusedButtonContent: Color,
	val buttonBorder: Color?,
	/**
	 * The part of the button with the countdown that has run out.
	 */
	val timer: Color,
	val focusedTimer: Color,
	/**
	 * A line under the focused button, or null for none.
	 */
	val underline: Color?,
)

private val EmberPrompt = PlayerPromptStyle(
	scrim = Brush.horizontalGradient(
		0f to Color.Black.copy(alpha = 0.92f),
		0.55f to Color.Black.copy(alpha = 0.6f),
		1f to Color.Black.copy(alpha = 0.2f),
	),
	label = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = EmberColors.TextSecondary),
	labelCaps = false,
	title = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = EmberColors.TextPrimary),
	thumbnailShape = RoundedCornerShape(2.dp),
	buttonShape = RoundedCornerShape(4.dp),
	buttonText = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 16.sp),
	button = Color(0x99595959),
	buttonContent = EmberColors.TextPrimary,
	focusedButton = EmberColors.TextPrimary,
	focusedButtonContent = EmberColors.Background,
	buttonBorder = null,
	timer = Color(0x40FFFFFF),
	focusedTimer = Color(0xFFBDBDBD),
	underline = null,
)

private val LuminaPrompt = PlayerPromptStyle(
	scrim = Brush.horizontalGradient(
		0f to LuminaColors.Background.copy(alpha = 0.95f),
		0.55f to LuminaColors.Background.copy(alpha = 0.7f),
		1f to LuminaColors.Background.copy(alpha = 0.3f),
	),
	label = TextStyle(
		fontFamily = LookFonts.NunitoSans,
		fontWeight = FontWeight.Bold,
		fontSize = 13.sp,
		letterSpacing = 2.sp,
		color = LuminaColors.SmallLabel,
	),
	labelCaps = true,
	title = TextStyle(fontFamily = LookFonts.NunitoSans, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = LuminaColors.TextPrimary),
	thumbnailShape = RoundedCornerShape(8.dp),
	buttonShape = RoundedCornerShape(6.dp),
	buttonText = TextStyle(fontFamily = LookFonts.NunitoSans, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.sp),
	button = LuminaColors.Button,
	buttonContent = LuminaColors.TextPrimary,
	focusedButton = LuminaColors.TextPrimary,
	focusedButtonContent = LuminaColors.Background,
	buttonBorder = null,
	timer = Color(0x40FFFFFF),
	focusedTimer = LuminaColors.SmallLabel,
	underline = null,
)

private val NocturnePrompt = PlayerPromptStyle(
	scrim = Brush.horizontalGradient(
		0f to NocturneColors.Background.copy(alpha = 0.95f),
		0.55f to NocturneColors.Background.copy(alpha = 0.7f),
		1f to NocturneColors.Background.copy(alpha = 0.3f),
	),
	label = TextStyle(
		fontFamily = LookFonts.Inter,
		fontWeight = FontWeight.Medium,
		fontSize = 12.sp,
		letterSpacing = 3.sp,
		color = Color(0xFF9C9CA3),
	),
	labelCaps = true,
	title = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Color.White),
	thumbnailShape = RoundedCornerShape(4.dp),
	buttonShape = RoundedCornerShape(50),
	buttonText = TextStyle(fontFamily = LookFonts.Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp),
	button = Color.Transparent,
	buttonContent = Color.White,
	focusedButton = Color.White,
	focusedButtonContent = Color.Black,
	buttonBorder = Color.White.copy(alpha = 0.4f),
	timer = Color(0x33FFFFFF),
	focusedTimer = Color(0xFFC9C9CF),
	underline = NocturneColors.Accent,
)

private fun promptStyle(style: HomeStyle): PlayerPromptStyle = when (style) {
	HomeStyle.LUMINA -> LuminaPrompt
	HomeStyle.NOCTURNE -> NocturnePrompt
	HomeStyle.EMBER, HomeStyle.CLASSIC -> EmberPrompt
}

/**
 * A button of the screen; [timer] is the part of the countdown that has run out, for the button with the countdown.
 */
private class PromptButton(
	val text: String,
	val onClick: () -> Unit,
	val timer: Float? = null,
	val onFocusLost: () -> Unit = {},
)

/**
 * The "Next up" screen in the style of a look: the next episode with Cancel and Watch Now, Watch Now counting down
 * like on the original screen (the countdown stops when the focus leaves it).
 */
@Composable
fun LookNextUpScreen(
	style: HomeStyle,
	title: String,
	thumbnail: JellyfinImage?,
	onConfirm: () -> Unit,
	onCancel: () -> Unit,
) {
	val userPreferences = koinInject<UserPreferences>()
	val timer = remember { Animatable(0f) }
	val scope = rememberCoroutineScope()

	LaunchedEffect(title) {
		val durationMillis = userPreferences[UserPreferences.nextUpTimeout]
		if (durationMillis == NEXTUP_TIMER_DISABLED) {
			timer.snapTo(0f)
		} else {
			timer.animateTo(1f, tween(durationMillis = durationMillis, easing = LinearEasing))
			onConfirm()
		}
	}

	PlayerPromptScreen(
		style = promptStyle(style),
		label = stringResource(R.string.lbl_next_up),
		title = title,
		thumbnail = thumbnail,
		buttons = listOf(
			PromptButton(stringResource(R.string.btn_cancel), onCancel),
			PromptButton(
				text = stringResource(R.string.watch_now),
				onClick = onConfirm,
				timer = timer.value,
				onFocusLost = { scope.launch { timer.snapTo(0f) } },
			),
		),
	)
}

/**
 * The "Are you still watching?" screen in the style of a look: Exit counts down like on the original screen (the
 * countdown stops when the focus leaves it), Continue Watching plays on.
 */
@Composable
fun LookStillWatchingScreen(
	style: HomeStyle,
	title: String,
	thumbnail: JellyfinImage?,
	timeoutMillis: Int,
	onConfirm: () -> Unit,
	onCancel: () -> Unit,
) {
	val timer = remember { Animatable(0f) }
	val scope = rememberCoroutineScope()

	LaunchedEffect(title) {
		// Count down in real time, also when the system animations are sped up or turned off
		withContext(FixedMotionDurationScale) {
			timer.animateTo(1f, tween(durationMillis = timeoutMillis, easing = LinearEasing))
		}
		onCancel()
	}

	PlayerPromptScreen(
		style = promptStyle(style),
		label = stringResource(R.string.still_watching_label),
		title = title,
		thumbnail = thumbnail,
		buttons = listOf(
			PromptButton(
				text = stringResource(R.string.lbl_exit),
				onClick = onCancel,
				timer = timer.value,
				onFocusLost = { scope.launch { timer.snapTo(0f) } },
			),
			PromptButton(stringResource(R.string.lbl_continue_watching), onConfirm),
		),
	)
}

private val ScreenMargin = 64.dp
private val ThumbnailHeight = 180.dp
private const val THUMBNAIL_ASPECT_RATIO = 16f / 9f
private val ButtonGap = 14.dp
private val ButtonHeight = 44.dp
private val ButtonMinWidth = 140.dp
private val ButtonPadding = 24.dp
private val UnderlineHeight = 2.dp
private const val PROMPT_FOCUS_MILLIS = 150

@Composable
private fun PlayerPromptScreen(
	style: PlayerPromptStyle,
	label: String,
	title: String,
	thumbnail: JellyfinImage?,
	buttons: List<PromptButton>,
) {
	val api = koinInject<ApiClient>()
	val requesters = remember(buttons.size) { List(buttons.size) { FocusRequester() } }
	val first = buttons.indexOfFirst { it.timer != null }.coerceAtLeast(0)

	Box(modifier = Modifier.fillMaxSize()) {
		AppBackground()
		Box(modifier = Modifier.fillMaxSize().background(style.scrim))

		Column(
			modifier = Modifier
				.align(Alignment.BottomStart)
				.padding(start = ScreenMargin, end = ScreenMargin, bottom = ScreenMargin),
		) {
			thumbnail?.let { image ->
				AsyncImage(
					modifier = Modifier
						.height(ThumbnailHeight)
						.aspectRatio(THUMBNAIL_ASPECT_RATIO)
						.clip(style.thumbnailShape),
					url = image.getUrl(api),
					blurHash = image.blurHash,
					aspectRatio = THUMBNAIL_ASPECT_RATIO,
					scaleType = ImageView.ScaleType.CENTER_CROP,
				)
				Spacer(Modifier.height(24.dp))
			}

			Text(
				text = if (style.labelCaps) label.uppercase(Locale.getDefault()) else label,
				style = style.label,
				maxLines = 1,
			)
			Spacer(Modifier.height(6.dp))
			Text(
				text = title,
				style = style.title,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.widthIn(max = 720.dp),
			)
			Spacer(Modifier.height(28.dp))

			Row(
				horizontalArrangement = Arrangement.spacedBy(ButtonGap),
				modifier = Modifier.focusGroup(),
			) {
				buttons.forEachIndexed { index, button ->
					PlayerPromptButton(
						button = button,
						style = style,
						modifier = Modifier
							.focusRequester(requesters[index])
							.focusProperties {
								up = FocusRequester.Cancel
								down = FocusRequester.Cancel
								if (index == 0) left = FocusRequester.Cancel
								if (index == buttons.lastIndex) right = FocusRequester.Cancel
							},
					)
				}
			}
		}
	}

	if (buttons.isNotEmpty()) InitialFocus(requesters[first])
}

@Composable
private fun PlayerPromptButton(
	button: PromptButton,
	style: PlayerPromptStyle,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val background by animateColorAsState(
		targetValue = if (focused) style.focusedButton else style.button,
		animationSpec = tween(PROMPT_FOCUS_MILLIS),
		label = "prompt button",
	)
	val content by animateColorAsState(
		targetValue = if (focused) style.focusedButtonContent else style.buttonContent,
		animationSpec = tween(PROMPT_FOCUS_MILLIS),
		label = "prompt button text",
	)
	val timer = button.timer ?: 0f
	val timerColor = if (focused) style.focusedTimer else style.timer
	val border = style.buttonBorder

	Column {
		Box(
			contentAlignment = Alignment.Center,
			modifier = modifier
				.heightIn(min = ButtonHeight)
				.widthIn(min = ButtonMinWidth)
				.onFocusChanged {
					if (focused && !it.isFocused) button.onFocusLost()
					focused = it.isFocused
				}
				.emberClickable(button.onClick)
				.clip(style.buttonShape)
				.background(background)
				.drawBehind {
					if (timer > 0f) drawRect(timerColor, size = size.copy(width = size.width * timer))
				}
				.then(
					if (border != null && !focused) Modifier.border(BorderStroke(1.dp, border), style.buttonShape)
					else Modifier
				)
				.padding(horizontal = ButtonPadding),
		) {
			Text(text = button.text, style = style.buttonText, color = content, maxLines = 1)
		}

		style.underline?.let { underline ->
			Spacer(Modifier.height(6.dp))
			Box(
				modifier = Modifier
					.width(ButtonMinWidth / 2)
					.height(UnderlineHeight)
					.align(Alignment.CenterHorizontally)
					.background(if (focused) underline else Color.Transparent, RoundedCornerShape(1.dp)),
			)
		}
	}
}
