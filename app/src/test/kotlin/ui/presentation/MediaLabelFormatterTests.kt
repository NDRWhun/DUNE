package org.jellyfin.androidtv.ui.presentation

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaProtocol
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaSourceType
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import java.util.UUID

private fun stream(type: MediaStreamType, width: Int? = null, height: Int? = null) = MediaStream(
	type = type,
	width = width,
	height = height,
	index = 0,
	isInterlaced = false,
	isDefault = true,
	isForced = false,
	isHearingImpaired = false,
	isOriginal = false,
	isExternal = false,
	isTextSubtitleStream = false,
	supportsExternalStream = false,
)

private fun mediaSource(vararg streams: MediaStream) = MediaSourceInfo(
	protocol = MediaProtocol.FILE,
	type = MediaSourceType.DEFAULT,
	isRemote = false,
	readAtNativeFramerate = false,
	ignoreDts = false,
	ignoreIndex = false,
	genPtsInput = false,
	supportsTranscoding = true,
	supportsDirectStream = true,
	supportsDirectPlay = true,
	isInfiniteStream = false,
	requiresOpening = false,
	requiresClosing = false,
	requiresLooping = false,
	supportsProbing = true,
	transcodingSubProtocol = MediaStreamProtocol.HTTP,
	hasSegments = false,
	mediaStreams = streams.toList(),
)

private fun movie(
	mediaSources: List<MediaSourceInfo>? = null,
	width: Int? = null,
	height: Int? = null,
) = BaseItemDto(
	id = UUID.randomUUID(),
	type = BaseItemKind.MOVIE,
	mediaSources = mediaSources,
	width = width,
	height = height,
)

class MediaLabelFormatterTests : FunSpec({
	test("formatCardResolution() uses the first video stream of the media sources") {
		val sources = listOf(
			mediaSource(stream(MediaStreamType.AUDIO)),
			mediaSource(stream(MediaStreamType.AUDIO), stream(MediaStreamType.VIDEO, 3840, 1600)),
			mediaSource(stream(MediaStreamType.VIDEO, 1920, 1080)),
		)

		MediaLabelFormatter.formatCardResolution(movie(mediaSources = sources)) shouldBe "4K"
	}

	test("formatCardResolution() prefers the media sources over the item size") {
		val sources = listOf(mediaSource(stream(MediaStreamType.VIDEO, 1920, 1080)))

		MediaLabelFormatter.formatCardResolution(movie(sources, width = 3840, height = 2160)) shouldBe "FHD"
	}

	test("formatCardResolution() skips video streams without a size") {
		val sources = listOf(mediaSource(stream(MediaStreamType.VIDEO), stream(MediaStreamType.VIDEO, 1280, 720)))

		MediaLabelFormatter.formatCardResolution(movie(mediaSources = sources)) shouldBe "HD"
	}

	test("formatCardResolution() uses the item size without media sources") {
		MediaLabelFormatter.formatCardResolution(movie(width = 1920, height = 1080)) shouldBe "FHD"
		MediaLabelFormatter.formatCardResolution(movie(width = 3840, height = 1600)) shouldBe "4K"
		MediaLabelFormatter.formatCardResolution(movie(mediaSources = emptyList(), width = 720, height = 576)) shouldBe "SD"
	}

	test("formatCardResolution() is null when the resolution is unknown") {
		MediaLabelFormatter.formatCardResolution(movie()) shouldBe null
		MediaLabelFormatter.formatCardResolution(movie(width = 1920)) shouldBe null
		MediaLabelFormatter.formatCardResolution(movie(mediaSources = listOf(mediaSource(stream(MediaStreamType.AUDIO))))) shouldBe null
	}
})
