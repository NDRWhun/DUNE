package org.jellyfin.androidtv.ui.home.looks.shared

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.util.locale
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val MINUTE_MILLIS = 60_000L

/**
 * The clock of the looks: the system clock in the app, a fixed time in screenshot tests.
 */
val LocalLookClock = staticCompositionLocalOf<Clock> { Clock.systemDefaultZone() }

/**
 * The current time, for date-based labels like "Recently added". It doesn't tick.
 */
@Composable
fun rememberLookNow(): LocalDateTime {
	val clock = LocalLookClock.current
	return remember(clock) { LocalDateTime.now(clock) }
}

/**
 * The time of day in the 12 or 24 hour format of the system, updated every minute.
 */
@Composable
fun LookClock(
	style: TextStyle,
	modifier: Modifier = Modifier,
) {
	val clock = LocalLookClock.current
	val context = LocalContext.current
	val formatter = remember(context) {
		val skeleton = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
		DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(context.locale, skeleton), context.locale)
	}

	var now by remember(clock) { mutableStateOf(LocalDateTime.now(clock)) }
	LaunchedEffect(clock) {
		while (true) {
			now = LocalDateTime.now(clock)
			delay(MINUTE_MILLIS - clock.millis() % MINUTE_MILLIS)
		}
	}

	Text(
		text = formatter.format(now),
		style = style,
		modifier = modifier,
	)
}
