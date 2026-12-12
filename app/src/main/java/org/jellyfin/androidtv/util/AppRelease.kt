package org.jellyfin.androidtv.util

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A published DUNE release and its APK, as the GitHub releases API describes them.
 */
data class AppRelease(
	/** The version, without the tag's "v" prefix, for example 0.1.3 */
	val version: String,
	/** The release notes as written on GitHub (Markdown), or an empty string */
	val notes: String,
	val apkUrl: String,
	/** The APK's size in bytes, or 0 if GitHub did not give one */
	val apkSize: Long,
	/** The APK's SHA-256 in lower-case hex, or null if GitHub publishes no digest for it */
	val apkSha256: String?,
)

private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

private val releaseJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class GitHubRelease(
	@SerialName("tag_name") val tagName: String,
	val body: String? = null,
	val assets: List<GitHubReleaseAsset> = emptyList(),
)

@Serializable
private data class GitHubReleaseAsset(
	val name: String,
	@SerialName("content_type") val contentType: String? = null,
	val state: String? = null,
	val size: Long = 0,
	val digest: String? = null,
	@SerialName("browser_download_url") val browserDownloadUrl: String,
)

/**
 * Reads a release from the GitHub releases API's JSON. Returns null if the release has no (fully uploaded) APK.
 *
 * @throws IllegalArgumentException if [json] is not a release
 */
fun parseGitHubRelease(json: String): AppRelease? {
	val release = releaseJson.decodeFromString(GitHubRelease.serializer(), json)
	val apk = release.assets.firstOrNull { asset ->
		(asset.state == null || asset.state == "uploaded") &&
			(asset.contentType == APK_MIME_TYPE || asset.name.endsWith(".apk", ignoreCase = true))
	} ?: return null

	return AppRelease(
		version = release.tagName.trim().trimStart('v', 'V'),
		notes = release.body.orEmpty(),
		apkUrl = apk.browserDownloadUrl,
		apkSize = apk.size,
		apkSha256 = parseSha256Digest(apk.digest),
	)
}

private val sha256Hex = Regex("[0-9a-f]{64}")

/**
 * Reads the hex SHA-256 from a GitHub asset digest such as "sha256:19a1…". Returns null for a missing digest or
 * one that uses another algorithm.
 */
fun parseSha256Digest(digest: String?): String? {
	val value = digest?.trim()?.lowercase() ?: return null
	if (!value.startsWith("sha256:")) return null
	return value.removePrefix("sha256:").takeIf { sha256Hex.matches(it) }
}

private val htmlComment = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
private val heading = Regex("""^\s{0,3}#{1,6}\s+""")
private val listItem = Regex("""^(\s*)[*+-]\s+""")
private val link = Regex("""!?\[([^\]]*)]\([^)\s]*\)""")
private val pullRequestLink = Regex("""\s+in\s+https://github\.com/[\w.-]+/[\w.-]+/pull/(\d+)""")
private val blankLines = Regex("""\n{3,}""")

/**
 * Turns GitHub release notes (Markdown) into plain text for a TV dialog. Heading, bold and code marks and link syntax
 * are removed, list items start with "•", the pull request links in GitHub's generated notes become "(#12)", and the
 * "Full Changelog" line is left out. Text longer than [maxLength] is cut at a line break or space and ends with "…".
 */
fun releaseNotesToPlainText(notes: String, maxLength: Int = 1500): String {
	val text = notes
		.replace("\r\n", "\n")
		.replace(htmlComment, "")
		.lines()
		.filterNot { it.contains("Full Changelog", ignoreCase = true) }
		.joinToString("\n") { line ->
			line
				.replace(heading, "")
				.replace(listItem, "\$1• ")
				.replace(link, "\$1")
				.replace(pullRequestLink, " (#\$1)")
				.replace("**", "")
				.replace("__", "")
				.replace("`", "")
				.trimEnd()
		}
		.replace(blankLines, "\n\n")
		.trim()

	if (text.length <= maxLength) return text

	var end = text.lastIndexOf('\n', maxLength)
	if (end < maxLength / 2) end = text.lastIndexOf(' ', maxLength)
	if (end < maxLength / 2) end = maxLength
	if (end > 0 && Character.isHighSurrogate(text[end - 1])) end--
	return text.substring(0, end).trimEnd() + "…"
}
