package org.jellyfin.androidtv.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val SHA256 = "19a1b0faae71c219ad40c32f3fa2210f895c466efa532f260e58bfc418a65423"

// Shortened from the GitHub releases API (GET /repos/{owner}/{repo}/releases/latest)
private val releaseJson = """
	{
		"url": "https://api.github.com/repos/NDRWhun/DUNE/releases/1",
		"tag_name": "v0.1.3",
		"name": "Dune v0.1.3",
		"draft": false,
		"prerelease": false,
		"body": "## What's Changed\r\n* Fix the updater by @NDRWhun in https://github.com/NDRWhun/DUNE/pull/9",
		"assets": [
			{
				"name": "notes.txt",
				"content_type": "text/plain",
				"state": "uploaded",
				"size": 12,
				"digest": null,
				"browser_download_url": "https://github.com/NDRWhun/DUNE/releases/download/v0.1.3/notes.txt"
			},
			{
				"name": "Dune.androidtv-0.1.3.apk",
				"label": "",
				"content_type": "application/vnd.android.package-archive",
				"state": "uploaded",
				"size": 35586113,
				"digest": "sha256:$SHA256",
				"download_count": 3,
				"browser_download_url": "https://github.com/NDRWhun/DUNE/releases/download/v0.1.3/Dune.androidtv-0.1.3.apk"
			}
		]
	}
""".trimIndent()

class AppReleaseTests : FunSpec({
	test("parseGitHubRelease() reads the version, notes and APK") {
		parseGitHubRelease(releaseJson) shouldBe AppRelease(
			version = "0.1.3",
			notes = "## What's Changed\r\n* Fix the updater by @NDRWhun in https://github.com/NDRWhun/DUNE/pull/9",
			apkUrl = "https://github.com/NDRWhun/DUNE/releases/download/v0.1.3/Dune.androidtv-0.1.3.apk",
			apkSize = 35586113,
			apkSha256 = SHA256,
		)
	}

	test("parseGitHubRelease() accepts a release without notes or digest") {
		val json = """
			{
				"tag_name": "v0.1.4",
				"body": null,
				"assets": [
					{
						"name": "Dune.androidtv-0.1.4.apk",
						"content_type": "application/octet-stream",
						"size": 100,
						"browser_download_url": "https://example.com/Dune.androidtv-0.1.4.apk"
					}
				]
			}
		""".trimIndent()

		parseGitHubRelease(json) shouldBe AppRelease(
			version = "0.1.4",
			notes = "",
			apkUrl = "https://example.com/Dune.androidtv-0.1.4.apk",
			apkSize = 100,
			apkSha256 = null,
		)
	}

	test("parseGitHubRelease() skips APKs that are not fully uploaded") {
		val json = """
			{
				"tag_name": "v0.1.4",
				"assets": [
					{
						"name": "Dune.androidtv-0.1.4.apk",
						"content_type": "application/vnd.android.package-archive",
						"state": "starter",
						"size": 0,
						"browser_download_url": "https://example.com/Dune.androidtv-0.1.4.apk"
					}
				]
			}
		""".trimIndent()

		parseGitHubRelease(json) shouldBe null
	}

	test("parseGitHubRelease() returns null for a release without an APK") {
		parseGitHubRelease("""{ "tag_name": "v0.1.4", "assets": [] }""") shouldBe null
	}

	test("parseGitHubRelease() rejects JSON that is not a release") {
		(runCatching { parseGitHubRelease("""{ "message": "Not Found" }""") }.exceptionOrNull() is IllegalArgumentException) shouldBe true
		(runCatching { parseGitHubRelease("<html>") }.exceptionOrNull() is IllegalArgumentException) shouldBe true
	}

	test("parseSha256Digest() reads SHA-256 digests only") {
		parseSha256Digest("sha256:$SHA256") shouldBe SHA256
		parseSha256Digest(" SHA256:${SHA256.uppercase()} ") shouldBe SHA256
		parseSha256Digest(null) shouldBe null
		parseSha256Digest("") shouldBe null
		parseSha256Digest(SHA256) shouldBe null
		parseSha256Digest("sha256:1234") shouldBe null
		parseSha256Digest("sha512:$SHA256$SHA256") shouldBe null
	}
})
