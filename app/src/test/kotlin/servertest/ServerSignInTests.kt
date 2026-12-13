package org.jellyfin.androidtv.servertest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.jellyfin.androidtv.auth.model.ApiClientErrorLoginState
import org.jellyfin.androidtv.auth.model.AuthenticatedState
import org.jellyfin.androidtv.auth.model.AuthenticatingState
import org.jellyfin.androidtv.auth.model.AutomaticAuthenticateMethod
import org.jellyfin.androidtv.auth.model.ConnectedState
import org.jellyfin.androidtv.auth.model.CredentialAuthenticateMethod
import org.jellyfin.androidtv.auth.model.PendingQuickConnectState
import org.jellyfin.androidtv.auth.model.PrivateUser
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.auth.repository.AuthenticationRepositoryImpl
import org.jellyfin.androidtv.auth.repository.ServerLogout
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.auth.repository.ServerRepositoryImpl
import org.jellyfin.androidtv.auth.repository.SessionRepositoryImpl
import org.jellyfin.androidtv.auth.repository.UserRepositoryImpl
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.auth.store.AuthenticationStore
import org.jellyfin.androidtv.preference.TelemetryPreferences
import org.jellyfin.androidtv.ui.startup.UserLoginViewModel
import org.jellyfin.sdk.api.client.extensions.authenticationApi
import org.jellyfin.sdk.model.ServerVersion
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/**
 * Adding the server and signing in, through the app's repositories and view model.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerSignInTests : FunSpec({
	val context = createTestContext()
	val authenticationStore = AuthenticationStore(context, mockk(relaxed = true))
	val authenticationPreferences = AuthenticationPreferences(context)
	val telemetryPreferences = TelemetryPreferences(context)
	val serverLogout = ServerLogout(ServerTestEnvironment.jellyfin, ServerTestEnvironment.deviceInfo, telemetryPreferences)
	val serverRepository = ServerRepositoryImpl(ServerTestEnvironment.jellyfin, authenticationStore, serverLogout)
	// The API client of the signed in user, which the session repository sets up
	val userApiClient = ServerTestEnvironment.jellyfin.createApi()
	val sessionRepository = SessionRepositoryImpl(
		authenticationPreferences = authenticationPreferences,
		authenticationStore = authenticationStore,
		userApiClient = userApiClient,
		preferencesRepository = mockk(relaxed = true),
		defaultDeviceInfo = ServerTestEnvironment.deviceInfo,
		userRepository = UserRepositoryImpl(),
		serverRepository = serverRepository,
		telemetryPreferences = telemetryPreferences,
	)
	val authenticationRepository = AuthenticationRepositoryImpl(
		jellyfin = ServerTestEnvironment.jellyfin,
		sessionRepository = sessionRepository,
		authenticationStore = authenticationStore,
		userApiClient = userApiClient,
		authenticationPreferences = authenticationPreferences,
		defaultDeviceInfo = ServerTestEnvironment.deviceInfo,
		serverLogout = serverLogout,
		imageHelper = mockk(relaxed = true),
	)

	lateinit var setup: ServerTestSetup
	lateinit var server: Server

	beforeSpec { setup = ServerTestEnvironment.setUp() }

	test("Adding a Jellyfin 12 server") {
		ServerRepository.minimumServerVersion shouldBe ServerVersion(12, 0, 0)

		val state = serverRepository.addServer(ServerTestEnvironment.address).toList().last()
		val connected = state.shouldBeInstanceOf<ConnectedState>()
		server = serverRepository.getServer(connected.id).shouldNotBeNull()

		server.versionSupported shouldBe true
		// No notice that the next update of the app needs a newer server
		val version = ServerVersion.fromString(server.version.shouldNotBeNull()).shouldNotBeNull()
		(version >= ServerRepository.upcomingMinimumServerVersion) shouldBe true
	}

	test("Signing in with a wrong password") {
		val states = authenticationRepository
			.authenticate(server, CredentialAuthenticateMethod(ServerTestEnvironment.USER_NAME, "wrong password"))
			.toList()

		states.last().shouldBeInstanceOf<ApiClientErrorLoginState>()
		sessionRepository.currentSession.value shouldBe null
	}

	test("Signing in with a password while the app still has the version from before a server update") {
		// The version the app saw before the server was updated, refreshed a moment ago
		val stored = authenticationStore.getServer(server.id).shouldNotBeNull()
		authenticationStore.putServer(
			server.id,
			stored.copy(version = "10.10.0", lastRefreshed = Instant.now().toEpochMilli()),
		)
		val outdatedServer = serverRepository.getServer(server.id).shouldNotBeNull()
		outdatedServer.versionSupported shouldBe false

		val method = CredentialAuthenticateMethod(ServerTestEnvironment.USER_NAME, ServerTestEnvironment.userPassword)
		val states = authenticationRepository.authenticate(outdatedServer, method).toList()

		states.last() shouldBe AuthenticatedState
		serverRepository.getServer(server.id).shouldNotBeNull().versionSupported shouldBe true
		sessionRepository.currentSession.value?.userId shouldBe setup.userId
		userApiClient.baseUrl shouldBe server.address
		userApiClient.accessToken.shouldNotBeNull()
		telemetryPreferences[TelemetryPreferences.crashReportUrl] shouldBe "${server.address.removeSuffix("/")}/ClientLog/Document"
	}

	test("Signing in again with the saved access token") {
		sessionRepository.destroyCurrentSession()
		val user = PrivateUser(
			id = setup.userId,
			serverId = server.id,
			name = ServerTestEnvironment.USER_NAME,
			accessToken = null,
			imageTag = null,
			lastUsed = 0,
		)

		val states = authenticationRepository.authenticate(server, AutomaticAuthenticateMethod(user)).toList()

		states shouldBe listOf(AuthenticatingState, AuthenticatedState)
		sessionRepository.currentSession.value?.userId shouldBe setup.userId
	}

	test("Signing in with Quick Connect") {
		sessionRepository.destroyCurrentSession()
		Dispatchers.setMain(Dispatchers.Default)
		try {
			val viewModel = UserLoginViewModel(
				ServerTestEnvironment.jellyfin,
				serverRepository,
				authenticationRepository,
				ServerTestEnvironment.deviceInfo,
			)
			viewModel.setServer(server.id)
			viewModel.initiateQuickconnect()
			val pending = viewModel.quickConnectState.value.shouldBeInstanceOf<PendingQuickConnectState>()

			// The user allows the code on a device where they are signed in
			val otherDevice = ServerTestEnvironment.createUserApi()
			otherDevice.authenticationApi.authorizeQuickConnect(code = pending.code).content shouldBe true

			// The view model asks the server every 5 seconds
			val state = withTimeout(60.seconds) {
				viewModel.loginState.first { state -> state != null && state != AuthenticatingState }
			}
			state shouldBe AuthenticatedState
			sessionRepository.currentSession.value?.userId shouldBe setup.userId
		} finally {
			Dispatchers.resetMain()
		}
	}

	test("No request signed in the way servers before Jellyfin 12 accepted") {
		LegacySignInGuard.findings.shouldBeEmpty()
	}
})
