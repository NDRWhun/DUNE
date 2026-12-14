package org.jellyfin.androidtv.ui.shared.buttons

import android.content.Context
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.R
import java.util.Locale

/**
 * Android TV compatible button with reliable DPAD focus visuals.
 */
class DetailButton @JvmOverloads constructor(
	context: Context
) : FrameLayout(context) {

	private var composeView: ComposeView
	private var currentText: String? = null
	private var currentIcon: Int = 0
	private var currentProgress: Float = 0f
	private var clickListener: OnClickListener? = null
	private var _isVisible = true
	private var _isActivated = false

	/**
	 * The style of the look of the screen, or null in the legacy Classic look, which keeps its buttons.
	 */
	private val lookStyle: DetailButtonLook? = DetailButtonLook.of(context)

	init {
		isFocusable = true
		isFocusableInTouchMode = true

		composeView = ComposeView(context).apply {
			isFocusable = false
			descendantFocusability = FOCUS_BLOCK_DESCENDANTS
		}

		addView(composeView)

		layoutParams = LayoutParams(
			LayoutParams.WRAP_CONTENT,
			LayoutParams.WRAP_CONTENT
		)

		super.setOnClickListener {
			clickListener?.onClick(it)
		}

		updateComposeContent()
	}

	override fun setOnClickListener(listener: OnClickListener?) {
		clickListener = listener
	}

	fun setLabel(text: String?) {
		currentText = text
		updateComposeContent()
	}

	fun setIcon(icon: Int) {
		currentIcon = icon
		updateComposeContent()
	}

	fun setProgress(progress: Float) {
		currentProgress = progress
		updateComposeContent()
	}

	override fun setActivated(activated: Boolean) {
		super.setActivated(activated)
		_isActivated = activated
		updateComposeContent()
	}

	private fun updateComposeContent() {
		composeView.setContent {
			val style = lookStyle
			if (style != null) {
				LookDetailButton(
					style = style,
					text = currentText,
					icon = currentIcon,
					progress = currentProgress,
					isActivated = _isActivated,
					onClick = { clickListener?.onClick(this@DetailButton) }
				)
			} else {
				DetailButtonComposable(
					text = currentText,
					icon = currentIcon,
					progress = currentProgress,
					isActivated = _isActivated,
					onClick = { clickListener?.onClick(this@DetailButton) }
				)
			}
		}
	}

	/**
	 * Whether the view has focus, kept up to date for the composable.
	 */
	@Composable
	private fun rememberFocused(): Boolean {
		var isFocused by remember { mutableStateOf(isFocused()) }

		DisposableEffect(Unit) {
			val listener = OnFocusChangeListener { _, hasFocus ->
				isFocused = hasFocus
			}
			setOnFocusChangeListener(listener)
			onDispose { setOnFocusChangeListener(null) }
		}

		LaunchedEffect(Unit) {
			while (true) {
				delay(100)
				if (isFocused != isFocused()) {
					isFocused = isFocused()
				}
			}
		}

		return isFocused
	}

	/**
	 * The button in a look: the shape, colours and font of the buttons of its home screen. The play and resume
	 * buttons always show their label, the others only with focus when the look wants it (an icon in a circle until
	 * then). A favourite or a watched title shows its icon in the look's accent colour, the resume button its progress
	 * as a thin bar.
	 */
	@Composable
	private fun LookDetailButton(
		style: DetailButtonLook,
		text: String?,
		icon: Int,
		progress: Float,
		isActivated: Boolean,
		onClick: () -> Unit
	) {
		val isFocused = rememberFocused()
		val isPrimary = icon == R.drawable.ic_resume || icon == R.drawable.ic_play
		val compact = style.labelsOnFocus && !isPrimary
		val showLabel = text != null && (!compact || isFocused)
		val shape = if (compact) CircleShape else RoundedCornerShape(style.rounding)

		val background by animateColorAsState(
			targetValue = if (isFocused) style.focusedBackground else style.background,
			animationSpec = tween(FOCUS_MILLIS),
			label = "background",
		)
		val content by animateColorAsState(
			targetValue = if (isFocused) style.focusedContent else style.content,
			animationSpec = tween(FOCUS_MILLIS),
			label = "content",
		)
		val iconColor = if (isActivated && icon != R.drawable.ic_resume) style.accent else content
		val label = if (style.allCaps) text?.uppercase(Locale.getDefault()) else text

		Box(
			modifier = Modifier
				.animateContentSize()
				.height(LookButtonHeight)
				.then(if (showLabel) Modifier else Modifier.width(LookButtonHeight))
				.clip(shape)
				.background(background)
				.then(
					if (isFocused && style.focusedBorderWidth > 0.dp) Modifier.border(style.focusedBorderWidth, style.focusedBorder, shape)
					else Modifier
				)
				.drawBehind {
					if (icon == R.drawable.ic_resume && progress > 0f) {
						val bar = 3.dp.toPx()
						drawRect(
							color = if (isFocused) style.focusedContent else style.progress,
							topLeft = Offset(0f, size.height - bar),
							size = Size(size.width * progress.coerceIn(0f, 1f), bar),
						)
					}
				}
				.clickable(onClick = onClick)
				.padding(horizontal = if (showLabel) 14.dp else 0.dp),
			contentAlignment = Alignment.Center
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.Center
			) {
				Icon(
					painter = painterResource(icon),
					contentDescription = text,
					tint = iconColor,
					modifier = Modifier.size(16.dp)
				)

				if (showLabel && label != null) {
					Text(
						text = label,
						fontSize = 12.sp,
						fontFamily = style.font,
						fontWeight = style.fontWeight,
						letterSpacing = style.letterSpacing,
						color = content,
						maxLines = 1,
						modifier = Modifier.padding(start = 6.dp)
					)
				}
			}
		}
	}

	@Composable
	private fun DetailButtonComposable(
		text: String?,
		icon: Int,
		progress: Float,
		isActivated: Boolean,
		onClick: () -> Unit
	) {
		var isFocused by remember { mutableStateOf(false) }

		DisposableEffect(Unit) {
			val listener = OnFocusChangeListener { _, hasFocus ->
				isFocused = hasFocus
			}
			setOnFocusChangeListener(listener)
			onDispose { setOnFocusChangeListener(null) }
		}

		LaunchedEffect(Unit) {
			while (true) {
				delay(100)
				if (isFocused != isFocused()) {
					isFocused = isFocused()
				}
			}
		}

		val isResumeButton = icon == R.drawable.ic_resume

		val backgroundColor = when {
			isFocused -> Color.White

			isActivated -> when (icon) {
				R.drawable.ic_heart ->
					Color(0xFFFF0000).copy(alpha = 0.4f)

				R.drawable.ic_watch ->
					Color(0xFF00FF00).copy(alpha = 0.2f)

				else ->
					Color.White.copy(alpha = 0.12f)
			}

			else -> Color.White.copy(alpha = 0.12f)
		}

		val foregroundColor = when {
			isFocused -> Color.Black
			isActivated -> Color.White
			else -> Color.White.copy(alpha = 0.85f)
		}

		Box(
			modifier = Modifier
				.animateContentSize()
				.clip(RoundedCornerShape(14.dp))
				.background(backgroundColor)
				.drawBehind {
					if (isResumeButton && progress > 0f) {
						drawRect(
							color = Color.White.copy(alpha = 0.3f),
							size = size.copy(
								width = size.width * progress.coerceIn(0f, 1f)
							)
						)
					}
				}
				.clickable(onClick = onClick)
				.padding(horizontal = 8.dp, vertical = 9.dp)
				.height(16.dp),
			contentAlignment = Alignment.Center
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.Center
			) {
				Icon(
					painter = painterResource(icon),
					contentDescription = text,
					tint = foregroundColor,
					modifier = Modifier.size(14.dp)
				)

				if (text != null) {
					Text(
						text = text,
						fontSize = 11.sp,
						fontWeight = FontWeight.Medium,
						color = foregroundColor,
						modifier = Modifier.padding(start = 4.dp)
					)
				}
			}
		}
	}

	companion object {
		private const val FOCUS_MILLIS = 150
		private val LookButtonHeight = 36.dp

		@JvmStatic
		fun create(
			context: Context,
			icon: Int,
			text: String,
			onClick: OnClickListener
		): DetailButton {
			return DetailButton(context).apply {
				setIcon(icon)
				setLabel(text)
				setOnClickListener(onClick)
			}
		}
	}
}
