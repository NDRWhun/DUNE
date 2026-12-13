package org.jellyfin.androidtv.ui.settings

import android.content.Context
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * The text in the language of [context].
 */
internal fun SettingText.resolve(context: Context): String = when (this) {
	is SettingText.Res -> {
		val resolved = args.map { if (it is SettingText) it.resolve(context) else it }
		if (resolved.isEmpty()) context.getString(id) else context.getString(id, *resolved.toTypedArray())
	}

	is SettingText.Plural -> context.resources.getQuantityString(id, count, number)
	is SettingText.Raw -> text
	is SettingText.FileSize -> Formatter.formatFileSize(context, bytes)
	is SettingText.Joined -> parts.joinToString(", ") { it.resolve(context) }
}

/**
 * The text in the language of the screen.
 */
@Composable
internal fun SettingText.text(): String = resolve(LocalContext.current)
