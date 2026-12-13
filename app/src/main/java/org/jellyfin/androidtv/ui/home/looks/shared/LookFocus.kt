package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.activity.OnBackPressedCallback
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

/**
 * How long focus has to stay on an item before focus-driven content (details under a row, a hero backdrop)
 * follows it. Moving quickly through a row then doesn't load every item on the way.
 */
const val LOOK_FOCUS_DEBOUNCE_MILLIS = 150L

/**
 * Frames to wait for a focus target to be composed and placed, for example after a scroll.
 */
private const val FOCUS_RETRY_FRAMES = 10

/**
 * Requests focus without throwing when the requester isn't attached to anything (yet).
 */
fun FocusRequester.tryRequestFocus(): Boolean = try {
	requestFocus()
} catch (@Suppress("SwallowedException") err: IllegalStateException) {
	false
}

/**
 * Requests focus, trying again for a few frames while the target isn't composed or placed yet. Use it after
 * scrolling a list, when the item to focus was off screen.
 */
suspend fun FocusRequester.awaitRequestFocus(frames: Int = FOCUS_RETRY_FRAMES): Boolean {
	repeat(frames) {
		if (tryRequestFocus()) return true
		withFrameNanos { }
	}
	return false
}

/**
 * Moves focus to [requester] as soon as [ready] is true and the target is placed, once per composition (so
 * again when the screen comes back). Put the requester on a focus group with `focusRestorer()`, like the row
 * list, and focus enters its first item or the one that was focused last.
 */
@Composable
fun InitialFocus(requester: FocusRequester, ready: Boolean = true) {
	var done by remember { mutableStateOf(false) }

	LaunchedEffect(ready) {
		if (ready && !done) {
			// Focus that arrives in the same moment as the first composition can go unnoticed: a button then
			// has focus without showing it. Wait for the first frame, when the target is placed and its own
			// focus listeners are running.
			withFrameNanos { }
			done = requester.awaitRequestFocus()
		}
	}
}

/**
 * Returns [value] once it has stayed the same for [delayMillis], for content that follows focus.
 */
@Composable
fun <T> rememberDebounced(value: T, delayMillis: Long = LOOK_FOCUS_DEBOUNCE_MILLIS): T {
	var debounced by remember { mutableStateOf(value) }

	LaunchedEffect(value) {
		if (debounced != value) {
			delay(delayMillis)
			debounced = value
		}
	}

	return debounced
}

/**
 * Handles the Back button while [enabled], before the activity does. When it's disabled Back goes on to the
 * activity, which goes back or shows the exit dialog on the home screen.
 *
 * Typical use in a look: enabled while focus is away from the top of the page, scrolling up and focusing the
 * menu on Back.
 */
@Composable
fun LookBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
	val currentOnBack by rememberUpdatedState(onBack)
	val callback = remember {
		object : OnBackPressedCallback(enabled) {
			override fun handleOnBackPressed() = currentOnBack()
		}
	}
	SideEffect { callback.isEnabled = enabled }

	val view = LocalView.current
	val lifecycleOwner = LocalLifecycleOwner.current
	DisposableEffect(view, lifecycleOwner) {
		val dispatcher = view.findViewTreeOnBackPressedDispatcherOwner()?.onBackPressedDispatcher
		// The last added callback goes first. The activity adds its own callback every time it starts, so this
		// one is added again on every resume to stay in front of it.
		val observer = LifecycleEventObserver { _, event ->
			when (event) {
				Lifecycle.Event.ON_RESUME -> dispatcher?.addCallback(callback)
				Lifecycle.Event.ON_PAUSE -> callback.remove()
				else -> Unit
			}
		}
		lifecycleOwner.lifecycle.addObserver(observer)

		onDispose {
			lifecycleOwner.lifecycle.removeObserver(observer)
			callback.remove()
		}
	}
}
