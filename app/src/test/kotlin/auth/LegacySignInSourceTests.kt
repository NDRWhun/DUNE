package org.jellyfin.androidtv.auth

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeGreaterThan
import java.io.File

/**
 * Ways of sending the access token, and address prefixes, that Jellyfin 12 no longer accepts. Jellyfin 12 only reads
 * the token from the Authorization header with the MediaBrowser scheme, or from the ApiKey query parameter.
 */
private val legacySignInPatterns = mapOf(
	"api_key query parameter" to Regex("""api_key""", RegexOption.IGNORE_CASE),
	"X-Emby header" to Regex("""X-Emby-""", RegexOption.IGNORE_CASE),
	"X-MediaBrowser header" to Regex("""X-MediaBrowser-""", RegexOption.IGNORE_CASE),
	// Also a string that starts with "Emby ", for a header put together in parts
	"Emby authorization scheme" to Regex("""\bEmby\s+(UserId|Client|Device|DeviceId|Version|Token)\b|"Emby\s"""),
	"/emby/ address prefix" to Regex("""/emby/""", RegexOption.IGNORE_CASE),
	"/mediabrowser/ address prefix" to Regex("""/mediabrowser/""", RegexOption.IGNORE_CASE),
)

private fun findLegacySignIn(text: String) = legacySignInPatterns.filterValues { it.containsMatchIn(text) }.keys

private val sourceExtensions = setOf("kt", "java", "xml")
private val skippedDirectories = setOf("build", "buildSrc", ".git", ".gradle", ".idea")

// The tests send the legacy forms on purpose. Every other source set (main, debug, a flavor) is checked.
private val testSourceSets = setOf("test", "androidTest", "testFixtures")

// The source set of a file is the folder after src, as in app/src/main/... or app/src/debug/...
private fun File.sourceSet(projectDir: File): String? {
	val segments = relativeTo(projectDir).invariantSeparatorsPath.split('/')
	val srcIndex = segments.indexOf("src")
	return if (srcIndex < 0) null else segments.getOrNull(srcIndex + 1)
}

class LegacySignInSourceTests : FunSpec({
	test("Each legacy way of signing in is recognized") {
		findLegacySignIn("""val url = "${'$'}baseUrl/Audio/${'$'}id/stream?api_key=${'$'}token"""") shouldContainExactly
			setOf("api_key query parameter")
		findLegacySignIn(""".addHeader("X-Emby-Token", token)""") shouldContainExactly setOf("X-Emby header")
		findLegacySignIn(""".addHeader("X-Emby-Authorization", header)""") shouldContainExactly setOf("X-Emby header")
		findLegacySignIn(""".addHeader("X-MediaBrowser-Token", token)""") shouldContainExactly
			setOf("X-MediaBrowser header")
		findLegacySignIn("""val header = "Emby UserId=\"${'$'}userId\", Client=\"Dune\""""") shouldContainExactly
			setOf("Emby authorization scheme")
		findLegacySignIn("""val header = "Emby " + parameters.joinToString(", ")""") shouldContainExactly
			setOf("Emby authorization scheme")
		findLegacySignIn("""append("Emby ")""") shouldContainExactly setOf("Emby authorization scheme")
		findLegacySignIn(""""${'$'}baseUrl/emby/Users/Me"""") shouldContainExactly setOf("/emby/ address prefix")
		findLegacySignIn(""""${'$'}baseUrl/mediabrowser/Users/Me"""") shouldContainExactly
			setOf("/mediabrowser/ address prefix")
	}

	test("The ways Jellyfin 12 accepts are not flagged") {
		findLegacySignIn("""MediaBrowser Client="Dune", Version="1.0", DeviceId="abc", Device="TV", Token="xyz"""")
			.shouldBeEmpty()
		findLegacySignIn("""/videos/abc/master.m3u8?ApiKey=xyz""").shouldBeEmpty()
		findLegacySignIn("""const val QUERY_ACCESS_TOKEN = "ApiKey"""").shouldBeEmpty()
		findLegacySignIn("""app = "emby",""").shouldBeEmpty()
	}

	test("The app's sources use no legacy way of signing in") {
		val projectDir = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
			.first { File(it, "settings.gradle.kts").isFile && File(it, "app").isDirectory }

		val sourceFiles = projectDir.walkTopDown()
			.onEnter { it.name !in skippedDirectories }
			.filter { it.isFile && it.extension in sourceExtensions }
			.filter { file -> file.sourceSet(projectDir).let { it != null && it !in testSourceSets } }
			.toList()

		// Make sure the search really looked at the app, so the test can't pass by finding no files
		sourceFiles.size shouldBeGreaterThan 500

		val findings = sourceFiles.flatMap { file ->
			file.readLines().mapIndexedNotNull { index, line ->
				val found = findLegacySignIn(line)
				if (found.isEmpty()) null else "${file.relativeTo(projectDir)}:${index + 1} uses $found"
			}
		}
		findings.shouldBeEmpty()
	}
})
