package org.jellyfin.androidtv.servertest

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.jellyfin.sdk.api.client.ApiClient

/**
 * The server side of signing in: a Jellyfin 12 server only accepts the Authorization header with the MediaBrowser
 * scheme and the ApiKey query parameter. The app's own requests are checked by [LegacySignInGuard] in the other tests.
 */
class ServerLegacySignInTests : FunSpec({
	// Sends the old sign-in methods on purpose, so without LegacySignInGuard
	val client = OkHttpClient()
	lateinit var api: ApiClient
	lateinit var token: String

	beforeSpec {
		ServerTestEnvironment.setUp()
		api = ServerTestEnvironment.createUserApi()
		token = requireNotNull(api.accessToken)
	}

	suspend fun status(path: String, vararg headers: Pair<String, String>, query: Pair<String, String>? = null): Int {
		val url = "${ServerTestEnvironment.address}$path".toHttpUrl().newBuilder()
			.apply { if (query != null) addQueryParameter(query.first, query.second) }
			.build()
		return client.get(url, *headers).use { response -> response.code }
	}

	test("The server accepts the Authorization header and the ApiKey query parameter") {
		status("/Users/Me", "Authorization" to api.authorizationHeader()) shouldBe 200
		status("/Users/Me", query = "ApiKey" to token) shouldBe 200
	}

	test("The server refuses the sign-in methods of servers before Jellyfin 12") {
		val header = api.authorizationHeader()

		withClue("api_key query parameter") { status("/Users/Me", query = "api_key" to token) shouldBe 401 }
		withClue("X-Emby-Token header") { status("/Users/Me", "X-Emby-Token" to token) shouldBe 401 }
		withClue("X-MediaBrowser-Token header") { status("/Users/Me", "X-MediaBrowser-Token" to token) shouldBe 401 }
		withClue("X-Emby-Authorization header") { status("/Users/Me", "X-Emby-Authorization" to header) shouldBe 401 }
		withClue("Emby authorization scheme") {
			status("/Users/Me", "Authorization" to header.replaceFirst("MediaBrowser ", "Emby ")) shouldBe 401
		}
	}

	test("The server has no addresses starting with /emby/ or /mediabrowser/") {
		status("/System/Info/Public") shouldBe 200
		status("/emby/System/Info/Public") shouldBe 404
		status("/mediabrowser/System/Info/Public") shouldBe 404
	}
})
