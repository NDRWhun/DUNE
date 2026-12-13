package org.jellyfin.androidtv.servertest

import android.net.Uri
import android.text.TextUtils
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.okhttp.OkHttpDataSource
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.jellyfin.androidtv.ui.home.looks.preview.ApiLookPreviewSource
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreviewClip
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreviewResult
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.systemApi
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The file of the first test video, see the server-tests job in .github/workflows/build.yml.
 */
private const val MOVIE_A_FILE = "Test Movie A (2001).mkv"

/**
 * MPEG-TS packets are 188 bytes long, and start with the sync byte.
 */
private const val TS_PACKET_SIZE = 188
private const val TS_SYNC_BYTE: Byte = 0x47

/**
 * The start of a PES packet of a video stream: MPEG-TS carries the video in these.
 */
private val videoPesStart = byteArrayOf(0x00, 0x00, 0x01, 0xE0.toByte())

/**
 * What the server logs when it ends a transcode and deletes its files, and when it does so because no player asked
 * for the transcode for a while.
 */
private const val TRANSCODE_ENDED = "Deleting partial stream file(s)"
private const val TRANSCODE_ABANDONED = "Transcoding kill timer stopped"

/**
 * The HLS playlist a transcode writes, in the server's log of the transcoder's command line.
 */
private val transcodePlaylist = Regex("""/[^"\s\\]+\.m3u8""")

/**
 * A segment of an HLS media playlist: its address, and where it starts and ends in the video.
 */
private class Segment(val url: HttpUrl, val start: Duration, val end: Duration)

/**
 * The segments of an HLS media playlist, with their addresses resolved against the playlist's own address.
 */
private fun segments(playlistUrl: HttpUrl, playlist: String): List<Segment> {
	val segments = mutableListOf<Segment>()
	var start = Duration.ZERO
	var length: Duration? = null

	for (line in playlist.lines().map(String::trim)) {
		if (line.startsWith("#EXTINF:")) {
			length = line.removePrefix("#EXTINF:").substringBefore(',').toDouble().seconds
		} else if (line.isNotEmpty() && !line.startsWith("#")) {
			val segmentLength = requireNotNull(length) { "No duration for the segment $line" }
			val url = requireNotNull(playlistUrl.resolve(line)) { "Invalid address in playlist: $line" }
			segments += Segment(url, start, start + segmentLength)
			start += segmentLength
			length = null
		}
	}

	return segments
}

/**
 * The first address in an HLS master playlist, resolved against the playlist's own address.
 */
private fun firstVariant(playlistUrl: HttpUrl, playlist: String): HttpUrl {
	val line = playlist.lines().map(String::trim).first { candidate -> candidate.isNotEmpty() && !candidate.startsWith("#") }
	return requireNotNull(playlistUrl.resolve(line)) { "Invalid address in playlist: $line" }
}

private fun ByteArray.containsSequence(sequence: ByteArray): Boolean = (0..size - sequence.size)
	.any { start -> sequence.indices.all { index -> this[start + index] == sequence[index] } }

/**
 * Loads [url] with the data source the app gives its players (PlaybackModule), like the preview player does.
 */
private suspend fun OkHttpDataSource.Factory.load(url: HttpUrl): ByteArray = withContext(Dispatchers.IO) {
	val uri = mockk<Uri> { every { this@mockk.toString() } returns url.toString() }
	val dataSource = createDataSource()
	try {
		dataSource.open(DataSpec.Builder().setUri(uri).build())
		DataSourceUtil.readToEnd(dataSource)
	} finally {
		dataSource.close()
	}
}

/**
 * The server's log, which only administrators may read. [mark] remembers how far it goes now, [sinceMark] gives the
 * lines the server logged after that.
 */
private class ServerLog(private val adminApi: ApiClient) {
	private var markedName: String? = null
	private var markedLength = 0

	suspend fun mark() {
		val (name, text) = read()
		markedName = name
		markedLength = text.length
	}

	suspend fun sinceMark(): List<String> {
		val (name, text) = read()
		// The server starts a new log every day
		val newText = if (name == markedName) text.drop(markedLength) else text
		return newText.lines()
	}

	private suspend fun read(): Pair<String, String> {
		val logs by adminApi.systemApi.getServerLogs()
		val name = logs.filter { log -> log.name.startsWith("log_") }.maxBy { log -> log.dateModified }.name
		val request = Request.Builder()
			.url(adminApi.createUrl("/System/Logs/Log", queryParameters = mapOf("name" to name)))
			.header("Authorization", adminApi.authorizationHeader())
			.build()

		val text = ServerTestEnvironment.httpClient.send(request).use { response ->
			check(response.isSuccessful) { "Reading the server's log failed with HTTP ${response.code}" }
			response.body.string()
		}
		return name to text
	}
}

/**
 * The muted video previews of the home looks: the transcode the server makes for them, loaded like the preview player
 * loads it, and the end of the transcode when a preview stops.
 */
class ServerPreviewTests : FunSpec({
	val dataSourceFactory = OkHttpDataSource.Factory(ServerTestEnvironment.httpClient)
	lateinit var setup: ServerTestSetup
	lateinit var api: ApiClient
	lateinit var log: ServerLog

	beforeSpec {
		setup = ServerTestEnvironment.setUp()
		api = ServerTestEnvironment.createUserApi()
		log = ServerLog(ServerTestEnvironment.createAdminApi())

		// The data source reads the length of responses with TextUtils, which the unit tests only have as a stub
		mockkStatic(TextUtils::class)
		every { TextUtils.isEmpty(any()) } answers { firstArg<CharSequence?>().isNullOrEmpty() }
	}

	afterSpec {
		unmockkStatic(TextUtils::class)
	}

	test("A preview streams a transcode of its clip over HLS, and ends the transcode when it stops") {
		val movieA = api.libraryApi.getItem(setup.movieA).content
		val source = ApiLookPreviewSource(api)

		// The test video is 20 seconds long, so the clip is shorter than in the app
		val clip = LookPreviewClip(start = 6.seconds, end = 12.seconds)
		val stream = source.open(movieA, clip).shouldBeInstanceOf<LookPreviewResult.Ready>().stream

		// A transcode to H.264 of at most 720p in MPEG-TS segments, never a copy of the original video
		val masterUrl = stream.url.toHttpUrl()
		LegacySignInGuard.check(masterUrl).shouldBeEmpty()
		masterUrl.encodedPath shouldEndWith "/master.m3u8"
		masterUrl.queryParameter("VideoCodec") shouldBe "h264"
		masterUrl.queryParameter("MaxWidth") shouldBe "1280"
		masterUrl.queryParameter("MaxHeight") shouldBe "720"
		masterUrl.queryParameter("SegmentContainer") shouldBe "ts"
		masterUrl.queryParameter("allowVideoStreamCopy") shouldBe "false"
		masterUrl.queryParameter("PlaySessionId") shouldBe stream.playSessionId

		log.mark()

		// The playlists, and the segment the clip starts in, which the server transcodes from there
		val master = dataSourceFactory.load(masterUrl).decodeToString()
		master shouldStartWith "#EXTM3U"
		val variantUrl = firstVariant(masterUrl, master)
		LegacySignInGuard.check(variantUrl).shouldBeEmpty()

		val variant = dataSourceFactory.load(variantUrl).decodeToString()
		val segment = segments(variantUrl, variant).first { candidate -> clip.start in candidate.start..<candidate.end }
		segment.start shouldBeGreaterThan Duration.ZERO
		LegacySignInGuard.check(segment.url).shouldBeEmpty()

		val bytes = dataSourceFactory.load(segment.url)
		bytes.size shouldBeGreaterThan 0
		bytes.size % TS_PACKET_SIZE shouldBe 0
		bytes.indices.step(TS_PACKET_SIZE).all { index -> bytes[index] == TS_SYNC_BYTE } shouldBe true
		bytes.containsSequence(videoPesStart) shouldBe true

		// The playlist the transcode writes, from its command line in the server's log
		val playlist = poll(20.seconds, "the transcode in the server's log") {
			log.sinceMark()
				.lastOrNull { line -> MOVIE_A_FILE in line && ".m3u8" in line }
				?.let { line -> transcodePlaylist.findAll(line).lastOrNull()?.value }
		}
		log.sinceMark().none { line -> TRANSCODE_ENDED in line && playlist in line } shouldBe true

		source.stop(stream)

		// The server ends the transcode right away, not a minute after the last request like for a player that left
		poll(20.seconds, "the end of the transcode") {
			log.sinceMark().firstOrNull { line -> TRANSCODE_ENDED in line && playlist in line }
		}
		val session = requireNotNull(stream.playSessionId)
		log.sinceMark().none { line -> TRANSCODE_ABANDONED in line && session in line } shouldBe true
	}

	test("Previews don't report playback") {
		val before = api.libraryApi.getItem(setup.movieA).content
		val source = ApiLookPreviewSource(api)
		val stream = source.open(before, LookPreviewClip(start = 6.seconds, end = 12.seconds))
			.shouldBeInstanceOf<LookPreviewResult.Ready>().stream

		val masterUrl = stream.url.toHttpUrl()
		val variantUrl = firstVariant(masterUrl, dataSourceFactory.load(masterUrl).decodeToString())
		val segment = segments(variantUrl, dataSourceFactory.load(variantUrl).decodeToString()).first()
		dataSourceFactory.load(segment.url).size shouldBeGreaterThan 0
		source.stop(stream)

		// The server shows nothing playing on this device, and the video's resume point stays
		val sessions by api.sessionApi.getSessions(deviceId = api.deviceInfo.id)
		sessions.mapNotNull { session -> session.nowPlayingItem }.shouldBeEmpty()
		api.libraryApi.getItem(setup.movieA).content.userData shouldBe before.userData
	}

	test("No request signed in the way servers before Jellyfin 12 accepted") {
		LegacySignInGuard.findings.shouldBeEmpty()
	}
})
