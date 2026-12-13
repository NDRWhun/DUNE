package org.jellyfin.androidtv.util

import timber.log.Timber

/**
 * Masks sign-in tokens in log messages, so the logs (and crash reports, which include them) don't carry them:
 * - in URL query parameters: ApiKey=…, access_token=… and token=…, also as older servers spell them
 * - in headers: Jellyfin's authorization header (Token="…") and the token headers of older servers
 * - in JSON: "AccessToken": "…", "access_token": "…"
 */
object LogRedaction {
	const val MASK = "<redacted>"

	// A token value: letters, digits and the characters of base64 and URL encoding
	private const val VALUE = """[\w.~%+/=-]+"""

	private val patterns = listOf(
		Regex("""(?i)\b((?:api_?key|access_?token|x-(?:emby|mediabrowser)-token|token)=)$VALUE"""),
		Regex("""(?i)\b(token=")[^"]*"""),
		Regex("""(?i)\b(x-(?:emby|mediabrowser)-token:\s*)$VALUE"""),
		Regex("""(?i)("access_?token"\s*:\s*")[^"]*"""),
	)

	fun redact(message: String): String {
		// Each pattern contains "token" or "key"
		if (!message.contains("token", ignoreCase = true) && !message.contains("key", ignoreCase = true)) return message

		return patterns.fold(message) { text, pattern -> pattern.replace(text) { "${it.groupValues[1]}$MASK" } }
	}
}

/**
 * [Timber.DebugTree] that masks sign-in tokens with [LogRedaction]. The message includes the stack trace of a
 * logged exception, so tokens in exception messages are masked too.
 */
class RedactingDebugTree : Timber.DebugTree() {
	override fun log(priority: Int, tag: String?, message: String, t: Throwable?) =
		super.log(priority, tag, LogRedaction.redact(message), t)
}
