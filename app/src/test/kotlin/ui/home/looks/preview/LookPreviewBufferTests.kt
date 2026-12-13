package org.jellyfin.androidtv.ui.home.looks.preview

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.longs.shouldBeGreaterThanOrEqual
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The longest HLS segments the server makes: 6 seconds when it copies the video, 3 when it transcodes it, like for
 * previews.
 */
private val LONGEST_SEGMENT = 6.seconds

class LookPreviewBufferTests : FunSpec({
	test("The buffers behind and ahead of the playback position hold the clip with the segments at its ends") {
		// Behind: going back to the start needs the clip from the key frame the segment of its start begins with.
		// Ahead: the player loads the whole clip, up to the end of the segment its end is in.
		ExoLookPreviewPlayer.BUFFER shouldBeGreaterThanOrEqualTo LookPreviewClip.LENGTH + LONGEST_SEGMENT
	}

	test("The memory for the clip holds it at the most the stream uses, with room to spare") {
		val clipWithSegments = LookPreviewClip.LENGTH + LONGEST_SEGMENT * 2
		val clipBytes = clipWithSegments.inWholeSeconds * LOOK_PREVIEW_BITRATE / Byte.SIZE_BITS

		ExoLookPreviewPlayer.MAX_BUFFER_BYTES.toLong() shouldBeGreaterThanOrEqual clipBytes * 3 / 2
	}

	test("The video fades out before the clip starts over") {
		ExoLookPreviewPlayer.LOOP_FADE shouldBeGreaterThan Duration.ZERO
		ExoLookPreviewPlayer.LOOP_FADE shouldBeLessThan LookPreviewClip.LENGTH
	}
})
