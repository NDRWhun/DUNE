package org.jellyfin.androidtv.servertest

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Fails every request that signs in the way only servers before Jellyfin 12 accepted: the api_key query parameter,
 * X-Emby and X-MediaBrowser headers, the Emby authorization scheme, and addresses starting with /emby/ or /mediabrowser/.
 *
 * The app catches some request errors, so the guard also keeps what it found, for [findings].
 */
object LegacySignInGuard : Interceptor {
	private val found = CopyOnWriteArrayList<String>()

	val findings: List<String> get() = found.toList()

	/**
	 * What a request to [url] with [headers] uses of the old sign-in methods. Leaves out the values, which can contain
	 * the access token.
	 */
	fun check(url: HttpUrl, headers: Headers? = null): List<String> = buildList {
		val path = url.encodedPath

		if (url.queryParameterNames.any { name -> name.equals("api_key", ignoreCase = true) }) {
			add("api_key query parameter on $path")
		}

		headers?.names()
			?.filter { name -> name.startsWith("X-Emby-", ignoreCase = true) || name.startsWith("X-MediaBrowser-", ignoreCase = true) }
			?.forEach { name -> add("$name header on $path") }

		if (headers?.values("Authorization").orEmpty().any { value -> value.trim().startsWith("Emby ", ignoreCase = true) }) {
			add("Emby authorization scheme on $path")
		}

		val prefix = url.pathSegments.firstOrNull()
		if (prefix.equals("emby", ignoreCase = true) || prefix.equals("mediabrowser", ignoreCase = true)) {
			add("/$prefix/ address prefix on $path")
		}
	}

	fun check(url: String): List<String> = check(url.toHttpUrl())

	override fun intercept(chain: Interceptor.Chain): Response {
		val request = chain.request()
		val problems = check(request.url, request.headers)
		if (problems.isNotEmpty()) {
			found += problems
			throw IOException("Request signs in the way servers before Jellyfin 12 accepted: ${problems.joinToString()}")
		}

		return chain.proceed(request)
	}
}

suspend fun OkHttpClient.send(request: Request): Response = withContext(Dispatchers.IO) {
	newCall(request).execute()
}

/**
 * GET [url] without credentials, like a player that only has the address.
 */
suspend fun OkHttpClient.get(url: HttpUrl, vararg headers: Pair<String, String>): Response = send(
	Request.Builder()
		.url(url)
		.apply { headers.forEach { (name, value) -> header(name, value) } }
		.build()
)

suspend fun OkHttpClient.get(url: String, vararg headers: Pair<String, String>): Response =
	get(url.toHttpUrl(), *headers)
