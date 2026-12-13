package org.jellyfin.androidtv.servertest

import android.util.Size
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jellyfin.androidtv.data.compat.VideoOptions
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.ui.itemdetail.createThemeSongUrl
import org.jellyfin.androidtv.ui.playback.PlaybackManager
import org.jellyfin.androidtv.ui.playback.createExternalPlayerSubtitleUrl
import org.jellyfin.androidtv.ui.playback.createExternalPlayerVideoUrl
import org.jellyfin.androidtv.util.apiclient.RemoteSubtitleRequests
import org.jellyfin.androidtv.util.apiclient.createPlaybackProgressInfo
import org.jellyfin.androidtv.util.apiclient.createPlaybackStartInfo
import org.jellyfin.androidtv.util.apiclient.createPlaybackStopInfo
import org.jellyfin.androidtv.util.profile.MediaCodecCapabilitiesTest
import org.jellyfin.androidtv.util.profile.createDeviceProfile
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.request.GetResumeItemsRequest

/**
 * Text of the subtitle file next to the first test video, see the server-tests job in .github/workflows/build.yml.
 */
private const val EXTERNAL_SUBTITLE_TEXT = "External subtitle"

/**
 * The first bytes of a Matroska file.
 */
private val matroskaSignature = listOf(0x1A, 0x45, 0xDF, 0xA3).map(Int::toByte)

/**
 * The app's device profile (createDeviceProfile) on a TV that decodes H.264 up to 4K, but not HEVC or AV1.
 */
private fun createTvDeviceProfile(): DeviceProfile {
	val maxResolution = mockk<Size> {
		every { width } returns 3840
		every { height } returns 2160
	}

	every { anyConstructed<MediaCodecCapabilitiesTest>().supportsAVC() } returns true
	every { anyConstructed<MediaCodecCapabilitiesTest>().supportsAVCHigh10() } returns false
	every { anyConstructed<MediaCodecCapabilitiesTest>().getAVCMainLevel() } returns 52
	every { anyConstructed<MediaCodecCapabilitiesTest>().getAVCHigh10Level() } returns 0
	every { anyConstructed<MediaCodecCapabilitiesTest>().supportsHevc() } returns false
	every { anyConstructed<MediaCodecCapabilitiesTest>().supportsHevcMain10() } returns false
	every { anyConstructed<MediaCodecCapabilitiesTest>().getHevcMainLevel() } returns 0
	every { anyConstructed<MediaCodecCapabilitiesTest>().getHevcMain10Level() } returns 0
	every { anyConstructed<MediaCodecCapabilitiesTest>().supportsAV1() } returns false
	every { anyConstructed<MediaCodecCapabilitiesTest>().supportsAV1Main10() } returns false
	every { anyConstructed<MediaCodecCapabilitiesTest>().getMaxResolution(any()) } returns maxResolution

	return createDeviceProfile(
		maxBitrate = 100_000_000,
		disableDirectPlay = false,
		isAC3Enabled = true,
		downMixAudio = false,
		assDirectPlay = false,
		pgsDirectPlay = false,
	)
}

/**
 * The lines of an HLS playlist that are addresses, resolved against the playlist's own address.
 */
private fun playlistUrls(playlistUrl: HttpUrl, playlist: String): List<HttpUrl> = playlist.lines()
	.map(String::trim)
	.filter { line -> line.isNotEmpty() && !line.startsWith("#") }
	.map { line -> requireNotNull(playlistUrl.resolve(line)) { "Invalid address in playlist: $line" } }

/**
 * Playback through the app's PlaybackManager, ReportingHelper and the addresses it hands to players and other apps.
 */
class ServerPlaybackTests : FunSpec({
	val httpClient = ServerTestEnvironment.httpClient
	lateinit var setup: ServerTestSetup
	lateinit var api: ApiClient
	lateinit var deviceProfile: DeviceProfile
	lateinit var movieA: BaseItemDto

	fun videoOptions(item: BaseItemDto) = VideoOptions().apply {
		itemId = item.id
		mediaSourceId = item.mediaSources?.firstOrNull()?.id
		profile = deviceProfile
	}

	beforeSpec {
		setup = ServerTestEnvironment.setUp()
		api = ServerTestEnvironment.createUserApi()
		mockkConstructor(MediaCodecCapabilitiesTest::class)
		deviceProfile = createTvDeviceProfile()
		movieA = api.libraryApi.getItem(setup.movieA).content
	}

	afterSpec {
		unmockkConstructor(MediaCodecCapabilitiesTest::class)
	}

	test("Direct play from an address without credentials") {
		val stream = PlaybackManager(api).getVideoStreamInfoInternal(videoOptions(movieA), 0).getOrThrow()

		stream.playMethod shouldBe PlayMethod.DIRECT_PLAY
		val url = stream.mediaUrl.shouldNotBeNull()
		LegacySignInGuard.check(url).shouldBeEmpty()
		url shouldNotContain requireNotNull(api.accessToken)

		httpClient.get(url, "Range" to "bytes=0-1023").use { response ->
			response.code shouldBe 206
			response.body.bytes().take(4) shouldBe matroskaSignature
		}
	}

	test("Transcoding over HLS") {
		val movieB = api.libraryApi.getItem(setup.movieB).content
		val playbackManager = PlaybackManager(api)
		val stream = playbackManager.getVideoStreamInfoInternal(videoOptions(movieB), 0).getOrThrow()

		stream.playMethod shouldBe PlayMethod.TRANSCODE
		val masterUrl = stream.mediaUrl.shouldNotBeNull().toHttpUrl()
		LegacySignInGuard.check(masterUrl).shouldBeEmpty()
		masterUrl.encodedPath shouldContain "master.m3u8"

		val master = httpClient.get(masterUrl).use { response ->
			response.code shouldBe 200
			response.body.string()
		}
		master shouldStartWith "#EXTM3U"
		val variantUrl = playlistUrls(masterUrl, master).first()
		LegacySignInGuard.check(variantUrl).shouldBeEmpty()

		val variant = httpClient.get(variantUrl).use { response ->
			response.code shouldBe 200
			response.body.string()
		}
		val segmentUrl = playlistUrls(variantUrl, variant).first()
		LegacySignInGuard.check(segmentUrl).shouldBeEmpty()
		httpClient.get(segmentUrl).use { response ->
			response.code shouldBe 200
			response.body.bytes().size shouldBeGreaterThan 0
		}

		// Without the access token in the address, the server refuses the playlist
		val withoutToken = masterUrl.newBuilder().removeAllQueryParameters("ApiKey").build()
		httpClient.get(withoutToken).use { response -> response.code shouldBe 401 }

		playbackManager.stopEncoding(stream)
	}

	test("Subtitles: the external file for the player, and every subtitle for external player apps") {
		val stream = PlaybackManager(api).getVideoStreamInfoInternal(videoOptions(movieA), 0).getOrThrow()
		val mediaSource = stream.mediaSource.shouldNotBeNull()
		val subtitles = mediaSource.mediaStreams.orEmpty().filter { it.type == MediaStreamType.SUBTITLE }
		subtitles shouldHaveSize 2

		// VideoManager loads external subtitles from the address in the playback information
		val external = subtitles.single { it.isExternal }
		external.deliveryMethod shouldBe SubtitleDeliveryMethod.EXTERNAL
		val deliveryUrl = api.createUrl(external.deliveryUrl.shouldNotBeNull(), ignorePathParameters = true)
		LegacySignInGuard.check(deliveryUrl).shouldBeEmpty()
		httpClient.get(deliveryUrl).use { response ->
			response.code shouldBe 200
			response.body.string() shouldContain EXTERNAL_SUBTITLE_TEXT
		}

		// ExternalPlayerActivity hands other apps the embedded and the external subtitle without an access token
		for (subtitle in subtitles) {
			val url = createExternalPlayerSubtitleUrl(api, movieA, mediaSource, subtitle)
			LegacySignInGuard.check(url).shouldBeEmpty()
			url shouldNotContain requireNotNull(api.accessToken)
			httpClient.get(url).use { response ->
				response.code shouldBe 200
				response.body.string() shouldContain "-->"
			}
		}
	}

	test("External player apps get the video without an access token") {
		val mediaSource = movieA.mediaSources.shouldNotBeNull().first()
		val url = createExternalPlayerVideoUrl(api, movieA, mediaSource)

		LegacySignInGuard.check(url).shouldBeEmpty()
		url shouldNotContain requireNotNull(api.accessToken)
		httpClient.get(url, "Range" to "bytes=0-1023").use { response ->
			response.code shouldBe 206
			response.body.bytes().take(4) shouldBe matroskaSignature
		}
	}

	test("Theme song from an address without credentials") {
		val themeMedia by api.libraryApi.getThemeMedia(itemId = movieA.id, userId = setup.userId)
		val track = themeMedia.themeSongsResult.shouldNotBeNull().items.single()
		val url = createThemeSongUrl(api, track.id).shouldNotBeNull()

		LegacySignInGuard.check(url).shouldBeEmpty()
		url shouldNotContain requireNotNull(api.accessToken)
		httpClient.get(url).use { response ->
			response.code shouldBe 200
			response.header("Content-Type").orEmpty() shouldStartWith "audio/"
			response.body.bytes().size shouldBeGreaterThan 0
		}
	}

	test("Searching and downloading subtitles like the subtitle popup") {
		httpClient.send(RemoteSubtitleRequests.search(api, movieA.id, "eng")).use { response ->
			response.code shouldBe 200
			// The test server has no subtitle providers, so the list is empty
			response.body.string().trim() shouldStartWith "["
		}

		// The server answers a download it cannot do the same way as one it can
		val json = """{"ItemId":"${movieA.id}","Language":"eng","MediaName":"${movieA.name}"}"""
		httpClient.send(RemoteSubtitleRequests.download(api, movieA.id, "none_0", json)).use { response ->
			response.code shouldBe 204
		}
	}

	test("Reporting playback start, progress and stop, and continuing later") {
		val stream = PlaybackManager(api).getVideoStreamInfoInternal(videoOptions(movieA), 0).getOrThrow()
		val position = movieA.runTimeTicks.shouldNotBeNull() * 3 / 10

		api.sessionApi.reportPlaybackStart(
			createPlaybackStartInfo(movieA, stream, 0, paused = false, audioStreamIndex = 1, subtitleStreamIndex = -1)
		)
		api.sessionApi.reportPlaybackProgress(
			createPlaybackProgressInfo(movieA, stream, position, paused = false, audioStreamIndex = 1, subtitleStreamIndex = -1)
		)

		// The server shows the video as playing on this device
		val sessions by api.sessionApi.getSessions(deviceId = api.deviceInfo.id)
		sessions.mapNotNull { session -> session.nowPlayingItem?.id } shouldContain movieA.id

		api.sessionApi.reportPlaybackStopped(createPlaybackStopInfo(movieA, stream, position))

		val userData = api.libraryApi.getItem(movieA.id).content.userData.shouldNotBeNull()
		userData.playbackPositionTicks shouldBe position
		userData.played shouldBe false

		// The home screen's Continue watching row (HomeFragmentHelper.loadResume)
		val resumeItems by api.libraryApi.getResumeItems(
			GetResumeItemsRequest(
				limit = 50,
				fields = ItemRepository.browseFields,
				imageTypeLimit = 1,
				enableTotalRecordCount = false,
				mediaTypes = listOf(MediaType.VIDEO),
				excludeItemTypes = listOf(BaseItemKind.AUDIO_BOOK),
			)
		)
		resumeItems.items.map { item -> item.id } shouldContain movieA.id
	}

	test("No request signed in the way servers before Jellyfin 12 accepted") {
		LegacySignInGuard.findings.shouldBeEmpty()
	}
})
