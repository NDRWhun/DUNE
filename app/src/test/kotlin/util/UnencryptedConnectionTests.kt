package org.jellyfin.androidtv.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.net.InetAddress
import java.net.UnknownHostException

private fun resolvesTo(vararg addresses: String): (String) -> Array<InetAddress> =
	{ addresses.map(InetAddress::getByName).toTypedArray() }

private val unknownHost: (String) -> Array<InetAddress> = { throw UnknownHostException(it) }

class UnencryptedConnectionTests : FunSpec({
	test("HTTPS addresses are encrypted") {
		UnencryptedConnection.isOverInternet("https://jellyfin.example", resolvesTo("198.51.100.7")) shouldBe false
		UnencryptedConnection.isOverInternet("https://203.0.113.10:8920") shouldBe false
	}

	test("HTTP addresses on the local network don't go over the internet") {
		UnencryptedConnection.isOverInternet("http://10.0.0.5:8096") shouldBe false
		UnencryptedConnection.isOverInternet("http://172.16.4.2:8096") shouldBe false
		UnencryptedConnection.isOverInternet("http://192.168.0.10:8096") shouldBe false
		UnencryptedConnection.isOverInternet("http://127.0.0.1:8096") shouldBe false
		UnencryptedConnection.isOverInternet("http://169.254.10.20:8096") shouldBe false
		UnencryptedConnection.isOverInternet("http://100.100.1.1:8096") shouldBe false
		UnencryptedConnection.isOverInternet("http://[fd12:3456::1]:8096") shouldBe false
		UnencryptedConnection.isOverInternet("http://[fe80::1]:8096") shouldBe false
		UnencryptedConnection.isOverInternet("http://[::1]:8096") shouldBe false
	}

	test("HTTP addresses outside the local network go over the internet") {
		UnencryptedConnection.isOverInternet("http://203.0.113.10:8096") shouldBe true
		UnencryptedConnection.isOverInternet("HTTP://198.51.100.7") shouldBe true
		UnencryptedConnection.isOverInternet("http://[2001:db8::1]:8096") shouldBe true
		UnencryptedConnection.isOverInternet("http://100.128.0.1:8096") shouldBe true
		UnencryptedConnection.isOverInternet("http://172.32.0.1:8096") shouldBe true
	}

	test("Host names count by the addresses they resolve to") {
		UnencryptedConnection.isOverInternet("http://jellyfin.example:8096", resolvesTo("10.0.0.5")) shouldBe false
		UnencryptedConnection.isOverInternet("http://jellyfin.example:8096", resolvesTo("198.51.100.7")) shouldBe true
		UnencryptedConnection.isOverInternet("http://jellyfin.example", resolvesTo("10.0.0.5", "2001:db8::1")) shouldBe true
	}

	test("Hosts that can't be resolved and invalid addresses count as local") {
		UnencryptedConnection.isOverInternet("http://jellyfin.example:8096", unknownHost) shouldBe false
		UnencryptedConnection.isOverInternet("not an address", unknownHost) shouldBe false
		UnencryptedConnection.isOverInternet("http://", unknownHost) shouldBe false
		UnencryptedConnection.isOverInternet("http://[invalid", unknownHost) shouldBe false
		UnencryptedConnection.isOverInternet("", unknownHost) shouldBe false
	}
})
