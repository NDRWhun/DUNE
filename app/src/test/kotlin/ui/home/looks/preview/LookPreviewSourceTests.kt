package org.jellyfin.androidtv.ui.home.looks.preview

import android.content.Context
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.mockk
import okhttp3.OkHttpClient
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.okhttp.OkHttpFactory
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.LocationType
import org.jellyfin.sdk.model.api.MediaProtocol
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaSourceType
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.PlaybackErrorCode
import org.jellyfin.sdk.model.api.PlaybackInfoDto
import org.jellyfin.sdk.model.api.PlaybackInfoResponse
import org.jellyfin.sdk.model.api.ProfileConditionType
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.request.GetEpisodesRequest
import org.jellyfin.sdk.model.api.request.GetSeasonsRequest
import java.util.UUID
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val TICKS_PER_MINUTE = 600_000_000L
private const val PLAY_SESSION_ID = "0123456789abcdef"

/**
 * An API client for a server at https://server.test/jellyfin, with an access token. It is only used to make
 * addresses.
 */
private fun createTestApi(): ApiClient = createJellyfin {
	context = mockk<Context>(relaxed = true)
	clientInfo = ClientInfo("Dune Android TV", "test")
	deviceInfo = DeviceInfo(id = "dune-test", name = "Dune test")
	val factory = OkHttpFactory(OkHttpClient())
	apiClientFactory = factory
	socketConnectionFactory = factory
}.createApi(baseUrl = "https://server.test/jellyfin", accessToken = "access-token")

/**
 * A file of a video with a transcode over HLS, as the server describes it. Tests change it with copy().
 */
private fun mediaSource(
	transcodingUrl: String? = "/videos/1234/master.m3u8?MediaSourceId=1234&VideoCodec=h264&AudioCodec=aac" +
		"&MaxWidth=1280&MaxHeight=720&PlaySessionId=$PLAY_SESSION_ID&ApiKey=access-token&allowVideoStreamCopy=false",
	streams: List<MediaStreamType> = listOf(MediaStreamType.VIDEO, MediaStreamType.AUDIO),
) = MediaSourceInfo(
	protocol = MediaProtocol.FILE,
	type = MediaSourceType.DEFAULT,
	isRemote = false,
	readAtNativeFramerate = false,
	ignoreDts = false,
	ignoreIndex = false,
	genPtsInput = false,
	supportsTranscoding = true,
	supportsDirectStream = false,
	supportsDirectPlay = false,
	isInfiniteStream = false,
	requiresOpening = false,
	requiresClosing = false,
	requiresLooping = false,
	supportsProbing = true,
	transcodingUrl = transcodingUrl,
	transcodingSubProtocol = MediaStreamProtocol.HLS,
	hasSegments = false,
	mediaStreams = streams.mapIndexed { index, type ->
		MediaStream(
			type = type,
			index = index,
			isInterlaced = false,
			isDefault = true,
			isForced = false,
			isHearingImpaired = false,
			isOriginal = false,
			isExternal = false,
			isTextSubtitleStream = false,
			supportsExternalStream = false,
		)
	},
)

private fun response(
	vararg sources: MediaSourceInfo,
	errorCode: PlaybackErrorCode? = null,
) = PlaybackInfoResponse(mediaSources = sources.toList(), playSessionId = PLAY_SESSION_ID, errorCode = errorCode)

private val clip = LookPreviewClip(start = 10.minutes, end = 10.minutes + 30.seconds)

private fun lookItem(kind: BaseItemKind, seriesId: UUID? = null) =
	LookItem(id = UUID.randomUUID(), kind = kind, name = "Title", seriesId = seriesId)

private fun video(
	id: UUID = UUID.randomUUID(),
	type: BaseItemKind = BaseItemKind.MOVIE,
	runtimeMinutes: Long? = 100,
	mediaType: MediaType = MediaType.VIDEO,
	locationType: LocationType = LocationType.FILE_SYSTEM,
) = BaseItemDto(
	id = id,
	type = type,
	runTimeTicks = runtimeMinutes?.let { it * TICKS_PER_MINUTE },
	mediaType = mediaType,
	locationType = locationType,
)

/**
 * A server with the items, seasons and episodes a test gives it.
 */
private class FakeServer : LookPreviewServer {
	val items = mutableMapOf<UUID, BaseItemDto>()
	val seriesSeasons = mutableListOf<BaseItemDto>()
	val seasonEpisodes = mutableMapOf<UUID, List<BaseItemDto>>()
	var answer: () -> PlaybackInfoResponse = { response(mediaSource()) }

	val seasonRequests = mutableListOf<GetSeasonsRequest>()
	val episodeRequests = mutableListOf<GetEpisodesRequest>()
	val playbackInfoRequests = mutableListOf<Pair<UUID, PlaybackInfoDto>>()
	val stoppedSessions = mutableListOf<String>()

	override suspend fun item(id: UUID): BaseItemDto = items.getValue(id)

	override suspend fun seasons(request: GetSeasonsRequest): List<BaseItemDto> {
		seasonRequests += request
		return seriesSeasons
	}

	override suspend fun episodes(request: GetEpisodesRequest): List<BaseItemDto> {
		episodeRequests += request
		val episodes = request.seasonId?.let { seasonId -> seasonEpisodes[seasonId] }.orEmpty()
		return episodes.take(request.limit ?: Int.MAX_VALUE)
	}

	override suspend fun playbackInfo(itemId: UUID, data: PlaybackInfoDto): PlaybackInfoResponse {
		playbackInfoRequests += itemId to data
		return answer()
	}

	override suspend fun stopEncoding(playSessionId: String) {
		stoppedSessions += playSessionId
	}

	val themes = mutableMapOf<UUID, List<BaseItemDto>>()
	var themeError: Exception? = null

	override suspend fun themeVideos(itemId: UUID): List<BaseItemDto> {
		themeError?.let { throw it }
		return themes[itemId].orEmpty()
	}

	override fun fileUrl(itemId: UUID) = "https://server.test/Videos/$itemId/stream?static=true"
}

class LookPreviewSourceTests : FunSpec({
	val api = createTestApi()

	test("The device profile has the server transcode everything to H.264 of at most 720p over HLS") {
		val profile = createLookPreviewDeviceProfile()

		profile.directPlayProfiles.shouldBeEmpty()
		profile.maxStreamingBitrate shouldBe 2_500_000

		val transcoding = profile.transcodingProfiles.single()
		transcoding.type shouldBe DlnaProfileType.VIDEO
		transcoding.protocol shouldBe MediaStreamProtocol.HLS
		transcoding.container shouldBe "ts"
		transcoding.videoCodec shouldBe "h264"
		transcoding.audioCodec shouldBe "aac"
		transcoding.maxAudioChannels shouldBe "1"

		val h264 = profile.codecProfiles.single { it.type == CodecType.VIDEO && it.codec == "h264" }
		fun limit(property: ProfileConditionValue) = h264.conditions
			.single { it.property == property && it.condition == ProfileConditionType.LESS_THAN_EQUAL }
			.value
		limit(ProfileConditionValue.WIDTH) shouldBe "1280"
		limit(ProfileConditionValue.HEIGHT) shouldBe "720"
		limit(ProfileConditionValue.VIDEO_FRAMERATE) shouldBe "30"
		limit(ProfileConditionValue.VIDEO_BIT_DEPTH) shouldBe "8"
	}

	test("The request asks for a transcode only, without subtitles or copies of the original streams") {
		val info = createLookPreviewPlaybackInfo()

		info.enableDirectPlay shouldBe false
		info.enableDirectStream shouldBe false
		info.enableTranscoding shouldBe true
		info.allowVideoStreamCopy shouldBe false
		info.allowAudioStreamCopy shouldBe false
		info.subtitleStreamIndex shouldBe -1
		info.maxStreamingBitrate shouldBe 2_500_000
		info.maxAudioChannels shouldBe 1
		info.autoOpenLiveStream shouldBe false
		info.deviceProfile.shouldNotBeNull().transcodingProfiles shouldHaveSize 1
	}

	test("A preview with sound asks for stereo, in the profile and the request") {
		val info = createLookPreviewPlaybackInfo(audioChannels = 2)

		info.maxAudioChannels shouldBe 2
		info.deviceProfile.shouldNotBeNull().transcodingProfiles.single().maxAudioChannels shouldBe "2"
		info.subtitleStreamIndex shouldBe -1
	}

	test("The stream is the server's transcoding address after the server's address, without the old sign-in") {
		val result = lookPreviewResult(api, response(mediaSource()), clip)

		val stream = result.shouldBeInstanceOf<LookPreviewResult.Ready>().stream
		stream.playSessionId shouldBe PLAY_SESSION_ID
		stream.clip shouldBe clip
		stream.url shouldStartWith "https://server.test/jellyfin/videos/1234/master.m3u8?"
		stream.url shouldContain "VideoCodec=h264"
		stream.url shouldContain "MaxHeight=720"
		stream.url shouldContain "allowVideoStreamCopy=false"
		stream.url.lowercase() shouldNotContain "api_key"
		stream.url.lowercase() shouldNotContain "/emby/"
	}

	test("The stream comes from the first file of the video") {
		val remote = mediaSource(transcodingUrl = "/remote/master.m3u8").copy(isRemote = true)
		val result = lookPreviewResult(api, response(remote, mediaSource()), clip)

		result.shouldBeInstanceOf<LookPreviewResult.Ready>().stream.url shouldContain "/videos/1234/"
	}

	test("Without a file with a video and a transcode over HLS, the title has no preview") {
		lookPreviewResult(api, response(), clip) shouldBe LookPreviewResult.Unavailable
		lookPreviewResult(api, response(mediaSource().copy(isRemote = true)), clip) shouldBe LookPreviewResult.Unavailable
		lookPreviewResult(api, response(mediaSource().copy(protocol = MediaProtocol.HTTP)), clip) shouldBe
			LookPreviewResult.Unavailable
		lookPreviewResult(api, response(mediaSource(streams = listOf(MediaStreamType.AUDIO))), clip) shouldBe
			LookPreviewResult.Unavailable
		lookPreviewResult(api, response(mediaSource(transcodingUrl = null)), clip) shouldBe
			LookPreviewResult.Unavailable
		val progressive = mediaSource().copy(transcodingSubProtocol = MediaStreamProtocol.HTTP)
		lookPreviewResult(api, response(progressive), clip) shouldBe LookPreviewResult.Unavailable
		lookPreviewResult(api, response(errorCode = PlaybackErrorCode.NO_COMPATIBLE_STREAM), clip) shouldBe
			LookPreviewResult.Unavailable
	}

	test("When the user may not transcode, the server refuses every preview") {
		lookPreviewResult(api, response(mediaSource(), errorCode = PlaybackErrorCode.NOT_ALLOWED), clip) shouldBe
			LookPreviewResult.Refused
		val withoutTranscoding = mediaSource(transcodingUrl = null).copy(supportsTranscoding = false)
		lookPreviewResult(api, response(withoutTranscoding), clip) shouldBe LookPreviewResult.Refused
	}

	test("A movie or an episode previews itself, from the clip the random point picks") {
		val server = FakeServer()
		val movie = video()
		server.items[movie.id] = movie
		val source = ApiLookPreviewSource(api, server)
		val item = LookItem(id = movie.id, kind = BaseItemKind.MOVIE, name = "Movie")

		val result = source.prepare(item, Random(7))

		val stream = result.shouldBeInstanceOf<LookPreviewResult.Ready>().stream
		val expected = lookPreviewClip(100.minutes, resume = null, Random(7)).shouldNotBeNull()
		stream.clip shouldBe expected
		val (itemId, request) = server.playbackInfoRequests.single()
		itemId shouldBe movie.id
		request shouldBe createLookPreviewPlaybackInfo()
	}

	test("A series previews the first episode of its first regular season") {
		val server = FakeServer()
		val series = lookItem(BaseItemKind.SERIES)
		val specials = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.SEASON, indexNumber = 0)
		val second = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.SEASON, indexNumber = 2)
		val first = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.SEASON, indexNumber = 1)
		server.seriesSeasons += listOf(specials, second, first)
		val pilot = video(type = BaseItemKind.EPISODE)
		server.seasonEpisodes[specials.id] = listOf(video(type = BaseItemKind.EPISODE))
		server.seasonEpisodes[second.id] = listOf(video(type = BaseItemKind.EPISODE))
		server.seasonEpisodes[first.id] = listOf(pilot, video(type = BaseItemKind.EPISODE))

		ApiLookPreviewSource(api, server).previewVideo(series) shouldBe pilot

		server.seasonRequests.single().seriesId shouldBe series.id
		val request = server.episodeRequests.single()
		request.seriesId shouldBe series.id
		request.seasonId shouldBe first.id
		request.limit shouldBe 1
		request.isMissing shouldBe false
	}

	test("A season previews its first episode") {
		val server = FakeServer()
		val seriesId = UUID.randomUUID()
		val season = lookItem(BaseItemKind.SEASON, seriesId = seriesId)
		val pilot = video(type = BaseItemKind.EPISODE)
		server.seasonEpisodes[season.id] = listOf(pilot, video(type = BaseItemKind.EPISODE))

		ApiLookPreviewSource(api, server).previewVideo(season) shouldBe pilot

		val request = server.episodeRequests.single()
		request.seriesId shouldBe seriesId
		request.seasonId shouldBe season.id
		server.seasonRequests.shouldBeEmpty()
	}

	test("No preview of a missing episode, a series without episodes or something that isn't a video") {
		val server = FakeServer()
		val source = ApiLookPreviewSource(api, server)

		val missing = video(type = BaseItemKind.EPISODE, locationType = LocationType.VIRTUAL)
		server.items[missing.id] = missing
		source.previewVideo(LookItem(id = missing.id, kind = BaseItemKind.EPISODE, name = "Missing")).shouldBeNull()

		val audio = video(mediaType = MediaType.AUDIO)
		server.items[audio.id] = audio
		source.previewVideo(LookItem(id = audio.id, kind = BaseItemKind.MOVIE, name = "Audio")).shouldBeNull()

		source.previewVideo(lookItem(BaseItemKind.SERIES)).shouldBeNull()
		source.previewVideo(lookItem(BaseItemKind.SEASON, seriesId = null)).shouldBeNull()
		source.previewVideo(lookItem(BaseItemKind.TV_CHANNEL)).shouldBeNull()
	}

	test("A title too short for a preview doesn't ask the server for a stream") {
		val server = FakeServer()
		val short = video(runtimeMinutes = 4)
		server.items[short.id] = short

		val item = LookItem(id = short.id, kind = BaseItemKind.MOVIE, name = "Short")

		ApiLookPreviewSource(api, server).prepare(item, Random(1)) shouldBe LookPreviewResult.Unavailable
		server.playbackInfoRequests.shouldBeEmpty()
	}

	test("When the server forbids playback information, the server refuses every preview") {
		val server = FakeServer()
		val movie = video()
		server.items[movie.id] = movie
		server.answer = { throw InvalidStatusException(403) }
		val item = LookItem(id = movie.id, kind = BaseItemKind.MOVIE, name = "Movie")

		ApiLookPreviewSource(api, server).prepare(item, Random(1)) shouldBe LookPreviewResult.Refused
	}

	test("A title with a ready-made clip plays it as a file, without asking for a transcode") {
		val server = FakeServer()
		val movie = video()
		server.items[movie.id] = movie
		val made = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.VIDEO,
			name = "dune-preview",
			runTimeTicks = 31 * 10_000_000L,
		)
		val other = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.VIDEO, name = "theme")
		server.themes[movie.id] = listOf(other, made)
		val item = LookItem(id = movie.id, kind = BaseItemKind.MOVIE, name = "Movie")

		val stream = ApiLookPreviewSource(api, server).prepare(item, Random(1))
			.shouldBeInstanceOf<LookPreviewResult.Ready>().stream

		stream.file shouldBe true
		stream.url shouldContain made.id.toString()
		stream.playSessionId.shouldBeNull()
		stream.clip shouldBe LookPreviewClip(start = 0.seconds, end = 30.seconds)
		server.playbackInfoRequests.shouldBeEmpty()
	}

	test("A short ready-made clip plays whole") {
		val server = FakeServer()
		val made = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.VIDEO,
			name = "dune-preview",
			runTimeTicks = 12 * 10_000_000L,
		)
		val item = LookItem(id = UUID.randomUUID(), kind = BaseItemKind.SERIES, name = "Series")
		server.themes[item.id] = listOf(made)

		val stream = ApiLookPreviewSource(api, server).readyClip(item).shouldNotBeNull()

		stream.clip shouldBe LookPreviewClip(start = 0.seconds, end = 12.seconds)
	}

	test("Without a ready-made clip, or when the server can't list theme videos, the preview is transcoded") {
		val server = FakeServer()
		val movie = video()
		server.items[movie.id] = movie
		server.themes[movie.id] = listOf(BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.VIDEO, name = "theme"))
		val item = LookItem(id = movie.id, kind = BaseItemKind.MOVIE, name = "Movie")
		val source = ApiLookPreviewSource(api, server)

		source.prepare(item, Random(1)).shouldBeInstanceOf<LookPreviewResult.Ready>().stream.file shouldBe false
		server.themeError = IllegalStateException("No theme videos")
		source.prepare(item, Random(1)).shouldBeInstanceOf<LookPreviewResult.Ready>().stream.file shouldBe false
		server.playbackInfoRequests shouldHaveSize 2
	}

	test("Stopping a ready-made clip asks the server for nothing") {
		val server = FakeServer()
		val stream = LookPreviewStream(url = "https://server.test/clip", playSessionId = null, clip = clip, file = true)

		ApiLookPreviewSource(api, server).stop(stream)

		server.stoppedSessions.shouldBeEmpty()
	}

	test("Stopping a preview stops the server's transcode of its play session") {
		val server = FakeServer()
		val stream = LookPreviewStream(url = "https://server.test/master.m3u8", playSessionId = PLAY_SESSION_ID, clip = clip)

		ApiLookPreviewSource(api, server).stop(stream)

		server.stoppedSessions shouldContainExactly listOf(PLAY_SESSION_ID)
	}
})
