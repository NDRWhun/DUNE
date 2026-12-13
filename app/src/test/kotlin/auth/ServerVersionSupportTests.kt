package org.jellyfin.androidtv.auth

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.auth.repository.ServerRepository
import java.util.UUID

private fun isSupported(version: String?) = Server(
	id = UUID.randomUUID(),
	name = "Jellyfin",
	address = "http://localhost:8096",
	version = version,
).versionSupported

class ServerVersionSupportTests : FunSpec({
	test("The too-old messages ask for Jellyfin 12.0") {
		ServerRepository.minimumServerVersion.toString() shouldBe "12.0"
	}

	test("Servers older than Jellyfin 12.0 are refused") {
		isSupported("10.9.11") shouldBe false
		isSupported("10.10.7") shouldBe false
		isSupported("10.11.5") shouldBe false
	}

	test("Jellyfin 12.0 and newer are accepted") {
		isSupported("12.0.0") shouldBe true
		isSupported("12.0.0.0") shouldBe true
		isSupported("12.4.0") shouldBe true
		isSupported("13.0.0") shouldBe true
	}

	test("A server without a readable version is refused") {
		isSupported(null) shouldBe false
		isSupported("") shouldBe false
		isSupported("unknown") shouldBe false
	}

	test("The notice about the next app update does not ask for less than the app needs") {
		(ServerRepository.upcomingMinimumServerVersion >= ServerRepository.minimumServerVersion) shouldBe true
	}
})
