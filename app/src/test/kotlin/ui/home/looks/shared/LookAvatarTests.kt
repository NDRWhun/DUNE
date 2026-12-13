package org.jellyfin.androidtv.ui.home.looks.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.UUID

class LookAvatarTests : FunSpec({
	fun user(name: String) = UUID.nameUUIDFromBytes(name.toByteArray())

	test("A user gets the same illustrated avatar every time") {
		val id = user("Robin")
		illustratedAvatar(id) shouldBe illustratedAvatar(UUID.fromString(id.toString()))
	}

	test("Users get all of the illustrated avatars") {
		val avatars = (1..200).map { illustratedAvatar(user("User $it")) }.toSet()
		avatars.size shouldBe 9
	}

	test("Every illustrated avatar of the picker has its own picture and name") {
		val avatars = IllustratedAvatar.entries
		avatars.map { it.drawable }.distinct().size shouldBe avatars.size
		avatars.map { it.label }.distinct().size shouldBe avatars.size
	}
})
