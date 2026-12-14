package org.jellyfin.androidtv.ui.playback

import org.jellyfin.sdk.model.api.MediaStream
import java.util.Locale

/**
 * A readable name for an audio track, like "Hungarian - 5.1 Dolby Atmos", built from the track's
 * language, channels and format instead of its title, which is often just the file name.
 * A short title that says something else (like "Commentary") is added in parentheses.
 */
fun MediaStream.audioTrackLabel(
	unknownLanguage: String,
	mono: String = "Mono",
	stereo: String = "Stereo",
	locale: Locale = Locale.getDefault(),
): String = audioTrackLabel(
	language = language,
	codec = codec,
	profile = profile,
	channels = channels,
	channelLayout = channelLayout,
	title = title,
	unknownLanguage = unknownLanguage,
	mono = mono,
	stereo = stereo,
	locale = locale,
)

fun audioTrackLabel(
	language: String?,
	codec: String?,
	profile: String?,
	channels: Int?,
	channelLayout: String?,
	title: String?,
	unknownLanguage: String,
	mono: String = "Mono",
	stereo: String = "Stereo",
	locale: Locale = Locale.getDefault(),
): String {
	val languageName = languageName(language, locale) ?: unknownLanguage
	// The language's own name ("Magyar") and its English name also count as known in a title
	val otherNames = language?.let { code ->
		val tag = languageLocale(code)
		listOf(tag.getDisplayLanguage(tag), tag.getDisplayLanguage(Locale.ENGLISH))
	}.orEmpty().filter { it.isNotBlank() }
	val format = listOfNotNull(channelName(channels, channelLayout, mono, stereo), formatName(codec, profile, title))
		.joinToString(" ")
		.ifBlank { null }
	val extra = descriptiveTitle(title, listOfNotNull(languageName, language, format, codec) + otherNames)

	return buildString {
		append(languageName)
		if (format != null) append(" - ").append(format)
		if (extra != null) append(" (").append(extra).append(')')
	}
}

/** The language's name in the app's language, or null when the track has none. */
internal fun languageName(code: String?, locale: Locale): String? {
	val value = code?.trim()?.takeIf { it.isNotEmpty() } ?: return null
	if (value.lowercase(Locale.ROOT) in setOf("und", "unk", "mis", "mul", "zxx", "unknown")) return null
	val name = languageLocale(value).getDisplayLanguage(locale)
		.takeIf { it.isNotBlank() && !it.equals(value, ignoreCase = true) }
		?: return value
	return name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}

// The bibliographic ISO 639-2 codes some files use, where they differ from the terminology codes
private val bibliographicCodes = mapOf(
	"alb" to "sq", "arm" to "hy", "baq" to "eu", "bur" to "my", "chi" to "zh", "cze" to "cs", "dut" to "nl",
	"fre" to "fr", "geo" to "ka", "ger" to "de", "gre" to "el", "ice" to "is", "mac" to "mk", "mao" to "mi",
	"may" to "ms", "per" to "fa", "rum" to "ro", "slo" to "sk", "tib" to "bo", "wel" to "cy",
)

// Three-letter codes ("hun") to two-letter ones ("hu"), which every Java and Android version can name
private val threeLetterCodes: Map<String, String> by lazy {
	Locale.getISOLanguages().mapNotNull { code ->
		runCatching { Locale.forLanguageTag(code).isO3Language }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { it to code }
	}.toMap() + bibliographicCodes
}

internal fun languageLocale(code: String): Locale {
	val tag = code.trim().replace('_', '-')
	val language = tag.substringBefore('-').lowercase(Locale.ROOT)
	val short = if (language.length == 3) threeLetterCodes[language] ?: language else language
	return Locale.forLanguageTag(short + tag.removePrefix(tag.substringBefore('-')))
}

internal fun channelName(
	channels: Int?,
	layout: String?,
	mono: String = "Mono",
	stereo: String = "Stereo",
): String? = when (channels) {
	null, 0 -> layout?.takeIf { it.isNotBlank() }
	1 -> mono
	2 -> stereo
	3 -> "2.1"
	6 -> "5.1"
	7 -> "6.1"
	8 -> "7.1"
	else -> layout?.takeIf { it.isNotBlank() }?.substringBefore('(') ?: "${channels}ch"
}

internal fun formatName(codec: String?, profile: String?, title: String?): String? {
	val c = codec?.lowercase(Locale.ROOT).orEmpty()
	val p = profile.orEmpty()
	val atmos = p.contains("atmos", ignoreCase = true) || title.orEmpty().contains("atmos", ignoreCase = true)
	return when {
		c == "truehd" || c == "mlp" -> if (atmos) "Dolby Atmos" else "Dolby TrueHD"
		c == "eac3" || c == "ec3" -> if (atmos) "Dolby Atmos" else "Dolby Digital Plus"
		c == "ac3" -> "Dolby Digital"
		c == "ac4" -> if (atmos) "Dolby Atmos" else "Dolby AC-4"
		c.startsWith("dts") || c == "dca" -> when {
			p.contains("DTS:X", ignoreCase = true) || p.contains("DTS-X", ignoreCase = true) -> "DTS:X"
			p.contains("MA", ignoreCase = false) -> "DTS-HD MA"
			p.contains("HRA", ignoreCase = true) || p.contains("HD", ignoreCase = true) -> "DTS-HD"
			else -> "DTS"
		}
		c == "aac" -> if (p.contains("HE", ignoreCase = true)) "HE-AAC" else "AAC"
		c == "flac" -> "FLAC"
		c == "alac" -> "ALAC"
		c == "opus" -> "Opus"
		c == "vorbis" -> "Vorbis"
		c == "mp3" -> "MP3"
		c == "mp2" -> "MP2"
		c.startsWith("pcm") -> "PCM"
		c.isBlank() -> null
		else -> c.uppercase(Locale.ROOT)
	}
}

private val fileExtension = Regex("""\.[A-Za-z0-9]{2,4}$""")
private val technicalWords = Regex(
	"""\b(ac-?3|e-?ac-?3|dd\+?|ddp|truehd|atmos|dts(-?hd)?|ma|aac|flac|opus|mp3|pcm|lpcm|stereo|mono|[257]\.[01]|\d+ ?ch|\d+ ?kbps|dolby|digital|plus|surround|audio|default|track \d+)\b""",
	RegexOption.IGNORE_CASE,
)

/** The track's title when it tells something the language and format don't, like "Commentary". */
internal fun descriptiveTitle(title: String?, known: List<String>): String? {
	val value = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
	if (value.length > 40) return null
	if (value.contains('/') || value.contains('\\') || value.contains('_') || fileExtension.containsMatchIn(value)) return null
	// Whatever is left after taking out the language, the format and technical words
	var rest = value
	known.forEach { rest = rest.replace(it, " ", ignoreCase = true) }
	rest = rest.replace(technicalWords, " ").replace(Regex("""[\s\-–—|:,.()\[\]]+"""), " ").trim()
	return if (rest.length >= 3) value else null
}
