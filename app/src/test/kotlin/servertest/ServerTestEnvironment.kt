package org.jellyfin.androidtv.servertest

import android.content.Context
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.authenticationApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.scheduledTaskApi
import org.jellyfin.sdk.api.client.extensions.startupApi
import org.jellyfin.sdk.api.client.extensions.systemApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.api.client.util.AuthorizationHeaderBuilder
import org.jellyfin.sdk.api.okhttp.OkHttpFactory
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CreateUserByName
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.StartupUserDto
import org.jellyfin.sdk.model.api.TaskCompletionStatus
import org.jellyfin.sdk.model.api.TaskState
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Items of the test media, as the libraries list them after the scan.
 */
class ServerTestSetup(
	val userId: UUID,
	val movieA: UUID,
	val movieB: UUID,
	val series: UUID,
)

/**
 * A new Jellyfin server for the tests in this package, at the address in the dune.servertests.url system property.
 *
 * The server-tests job in .github/workflows/build.yml starts it with the media it generates. [setUp] completes the
 * startup wizard, creates the user the app signs in as, and adds and scans the libraries, once for all tests.
 */
object ServerTestEnvironment {
	val address: String = requireNotNull(System.getProperty("dune.servertests.url")) {
		"The address of a Jellyfin server is missing (dune.servertests.url)"
	}.removeSuffix("/")

	const val USER_NAME = "dune"
	val userPassword = UUID.randomUUID().toString()

	private const val ADMIN_NAME = "admin"
	private val adminPassword = UUID.randomUUID().toString()

	val clientInfo = ClientInfo("Dune Android TV", "servertest")
	val deviceInfo = DeviceInfo(id = "dune-servertest", name = "Dune server test")

	/**
	 * Client for the addresses the app hands to players and other apps. [LegacySignInGuard] fails every request that
	 * signs in the way servers before Jellyfin 12 accepted.
	 */
	val httpClient: OkHttpClient = OkHttpClient.Builder()
		.addInterceptor(LegacySignInGuard)
		// The first HLS segment waits for the server to transcode it
		.readTimeout(60, TimeUnit.SECONDS)
		.build()

	/**
	 * The SDK set up like the app does it (AppModule), with [httpClient] underneath every API client.
	 */
	val jellyfin: Jellyfin = createJellyfin {
		context = mockk<Context>(relaxed = true)
		clientInfo = this@ServerTestEnvironment.clientInfo
		deviceInfo = this@ServerTestEnvironment.deviceInfo
		val factory = OkHttpFactory(httpClient)
		apiClientFactory = factory
		socketConnectionFactory = factory
		minimumServerVersion = ServerRepository.minimumServerVersion
	}

	private val setupMutex = Mutex()
	private var setup: ServerTestSetup? = null

	suspend fun setUp(): ServerTestSetup = setupMutex.withLock {
		setup ?: createSetup().also { setup = it }
	}

	/**
	 * Sign in as the app's user, as another device. The server ends the earlier sign-in of a user on the same device, so
	 * every call has its own device id.
	 */
	suspend fun createUserApi(): ApiClient = signIn(USER_NAME, userPassword)

	/**
	 * Sign in as the server's administrator, as another device, for what only administrators may read, like the
	 * server's log.
	 */
	suspend fun createAdminApi(): ApiClient = signIn(ADMIN_NAME, adminPassword)

	private suspend fun signIn(name: String, password: String): ApiClient {
		val api = jellyfin.createApi(address, deviceInfo = deviceInfo.copy(id = "${deviceInfo.id}-${UUID.randomUUID()}"))
		val result by api.authenticationApi.authenticateUserByName(name, password)
		api.update(accessToken = requireNotNull(result.accessToken))
		return api
	}

	@Suppress("DEPRECATION")
	private suspend fun createSetup(): ServerTestSetup {
		val api = jellyfin.createApi(address)
		val info = poll(2.minutes, "the server to start") {
			runCatching { api.systemApi.getPublicSystemInfo().content }.getOrNull()
		}
		check(info.startupWizardCompleted == false) { "The server tests need a new server" }

		// Startup wizard. Like the web client, ask for the first user first: the server creates it then.
		api.startupApi.getFirstUser()
		api.startupApi.updateStartupUser(StartupUserDto(name = ADMIN_NAME, password = adminPassword))
		api.startupApi.completeWizard()

		val adminSignIn by api.authenticationApi.authenticateUserByName(ADMIN_NAME, adminPassword)
		val adminApi = jellyfin.createApi(
			baseUrl = address,
			accessToken = adminSignIn.accessToken,
			deviceInfo = DeviceInfo(id = "dune-servertest-admin", name = "Dune server test admin"),
		)

		val configuration by adminApi.systemApi.getConfiguration()
		adminApi.systemApi.updateConfiguration(
			configuration.copy(
				quickConnectAvailable = true,
				// The test videos are shorter than the 5 minutes the server needs before it keeps a position
				minResumeDurationSeconds = 0,
			)
		)

		val user by adminApi.userApi.createUserByName(CreateUserByName(name = USER_NAME, password = userPassword))
		// The subtitle search popup needs this permission
		adminApi.userApi.updateUserPolicy(user.id, requireNotNull(user.policy).copy(enableSubtitleManagement = true))

		adminApi.addLibrary("Movies", "movies", "/media/movies", listOf("Movie"))
		adminApi.addLibrary("Shows", "tvshows", "/media/shows", listOf("Series", "Season", "Episode"))

		suspend fun getScanTask() = adminApi.scheduledTaskApi.getTasks().content
			.single { task -> task.key == "RefreshLibrary" }

		val earlierScan = getScanTask().lastExecutionResult
		adminApi.libraryApi.refreshLibrary()

		val scan = poll(5.minutes, "the library scan") {
			getScanTask()
				.takeIf { task -> task.state == TaskState.IDLE }
				?.lastExecutionResult
				?.takeIf { result -> result != earlierScan }
		}
		check(scan.status == TaskCompletionStatus.COMPLETED) { "The library scan ended with ${scan.status}" }

		val items by adminApi.libraryApi.getItems(
			recursive = true,
			includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
			fields = setOf(ItemFields.PATH),
		)
		fun find(path: String): BaseItemDto = items.items.firstOrNull { item -> item.path?.endsWith(path) == true }
			?: error("The scan did not find $path, only ${items.items.map { item -> item.path }}")

		return ServerTestSetup(
			userId = user.id,
			movieA = find("/Test Movie A (2001)/Test Movie A (2001).mkv").id,
			movieB = find("/Test Movie B (2002)/Test Movie B (2002).mkv").id,
			series = find("/Test Show").id,
		)
	}

	/**
	 * Add a library without the metadata and image providers that look the media up on the internet.
	 *
	 * The SDK model of the library options has every option as a required value, so this sends the few it needs as
	 * JSON.
	 */
	private suspend fun ApiClient.addLibrary(name: String, collectionType: String, path: String, itemTypes: List<String>) {
		val typeOptions = itemTypes.joinToString(",") { type ->
			"""{"Type":"$type","MetadataFetchers":[],"ImageFetchers":[]}"""
		}
		val body = """{"LibraryOptions":{"EnableRealtimeMonitor":false,"TypeOptions":[$typeOptions]}}"""
		val request = Request.Builder()
			.url(
				createUrl(
					"/Library/VirtualFolders",
					queryParameters = mapOf("name" to name, "collectionType" to collectionType, "paths" to path),
				)
			)
			.header("Authorization", authorizationHeader())
			.post(body.toRequestBody("application/json".toMediaType()))
			.build()

		httpClient.send(request).use { response ->
			check(response.isSuccessful) { "Adding the $name library failed with HTTP ${response.code}" }
		}
	}
}

/**
 * The Authorization header the SDK sends for this client, with the access token.
 */
fun ApiClient.authorizationHeader(): String = AuthorizationHeaderBuilder.buildHeader(
	clientName = clientInfo.name,
	clientVersion = clientInfo.version,
	deviceId = deviceInfo.id,
	deviceName = deviceInfo.name,
	accessToken = accessToken,
)

/**
 * Call [check] every 2 seconds until it returns a value, for at most [timeout].
 */
suspend fun <T : Any> poll(timeout: Duration, what: String, check: suspend () -> T?): T {
	val end = TimeSource.Monotonic.markNow() + timeout
	while (true) {
		check()?.let { result -> return result }
		if (end.hasPassedNow()) throw AssertionError("Waited $timeout for $what")
		delay(2.seconds)
	}
}
