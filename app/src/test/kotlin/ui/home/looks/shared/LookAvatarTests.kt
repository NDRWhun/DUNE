package org.jellyfin.androidtv.ui.home.looks.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.R
import java.util.UUID

class LookAvatarTests : FunSpec({
	fun user(name: String) = UUID.nameUUIDFromBytes(name.toByteArray())

	test("A user gets the same illustrated avatar every time") {
		val id = user("Robin")
		illustratedAvatar(id) shouldBe illustratedAvatar(UUID.fromString(id.toString()))
	}

	test("Users without a picture get one of the first nine avatars, and all of them are used") {
		val avatars = (1..200).map { illustratedAvatar(user("User $it")) }.toSet()
		avatars shouldBe IllustratedAvatar.automatic.map { it.drawable }.toSet()
		IllustratedAvatar.automatic.size shouldBe 9
		IllustratedAvatar.automatic.last() shouldBe IllustratedAvatar.CACTUS
	}

	test("A user keeps the same automatic avatar when the picker gets more avatars") {
		// The sample user Robin had the fox before the genre avatars were added (see SampleLookData)
		illustratedAvatar(user("user")) shouldBe R.drawable.look_avatar_fox
		IllustratedAvatar.entries.take(9) shouldBe IllustratedAvatar.automatic
	}

	test("Every illustrated avatar of the picker has its own picture and name") {
		val avatars = IllustratedAvatar.entries
		avatars.map { it.drawable }.distinct().size shouldBe avatars.size
		avatars.map { it.label }.distinct().size shouldBe avatars.size
	}
})
