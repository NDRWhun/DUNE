package org.jellyfin.androidtv.ui.home.looks.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.util.UUID

class LookPlaybackTests : FunSpec({
	fun movie(positionMinutes: Long?): BaseItemDto {
		val id = UUID.randomUUID()
		return BaseItemDto(
			id = id,
			type = BaseItemKind.MOVIE,
			userData = positionMinutes?.let {
				UserItemDataDto(
					playbackPositionTicks = it * 60 * 10_000_000,
					playCount = 0,
					isFavorite = false,
					played = false,
					key = "key",
					itemId = id,
				)
			},
		)
	}

	test("Playback resumes where it was left, minus the resume preroll setting") {
		lookStartPosition(movie(positionMinutes = 42), resumePreroll = "0") shouldBe 42 * 60 * 1000
		lookStartPosition(movie(positionMinutes = 42), resumePreroll = "10") shouldBe (42 * 60 - 10) * 1000
	}

	test("Items that weren't started play from the beginning") {
		lookStartPosition(movie(positionMinutes = null), resumePreroll = "10") shouldBe 0
		lookStartPosition(movie(positionMinutes = 0), resumePreroll = "10") shouldBe 0
	}

	test("The preroll never goes before the beginning, and an invalid setting is ignored") {
		lookStartPosition(movie(positionMinutes = 1), resumePreroll = "120") shouldBe 0
		lookStartPosition(movie(positionMinutes = 1), resumePreroll = "") shouldBe 60 * 1000
	}

	test("Videos, series and seasons play, other items open") {
		fun item(kind: BaseItemKind) = LookItem(id = UUID.randomUUID(), kind = kind, name = kind.name)

		listOf(BaseItemKind.MOVIE, BaseItemKind.EPISODE, BaseItemKind.VIDEO, BaseItemKind.SERIES, BaseItemKind.SEASON)
			.forEach { item(it).playsDirectly shouldBe true }
		listOf(BaseItemKind.MUSIC_ALBUM, BaseItemKind.PHOTO, BaseItemKind.FOLDER, BaseItemKind.BOX_SET)
			.forEach { item(it).playsDirectly shouldBe false }
	}
})
