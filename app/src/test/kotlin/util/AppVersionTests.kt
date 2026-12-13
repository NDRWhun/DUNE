package org.jellyfin.androidtv.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.math.sign

// -1 if a is older than b, 0 if they are the same version, 1 if a is newer
private fun order(a: String, b: String) = compareAppVersions(a, b).sign

class AppVersionTests : FunSpec({
	test("A test build is older than the release with the same number") {
		order("0.1.2-dev.5", "0.1.2") shouldBe -1
		order("0.1.2", "0.1.2-dev.5") shouldBe 1
		order("0.1.2-beta.1", "0.1.2") shouldBe -1
	}

	test("Version numbers are compared as numbers") {
		order("0.1.10", "0.1.9") shouldBe 1
		order("0.1.9", "0.1.10") shouldBe -1
		order("0.10.0", "0.9.9") shouldBe 1
		order("1.0.0", "0.99.99") shouldBe 1
	}

	test("Equal versions compare as equal") {
		order("0.1.2", "0.1.2") shouldBe 0
		order("v0.1.2", "0.1.2") shouldBe 0
		order("0.1", "0.1.0") shouldBe 0
		order("0.1.3-dev.4", "0.1.3-dev.4") shouldBe 0
		order("0.1.2+build.7", "0.1.2") shouldBe 0
	}

	// CI builds every push as X.Y.(Z+1)-dev.N, where vX.Y.Z is the last release and N counts the commits since then
	test("A CI test build is newer than the release it follows and older than the next one") {
		order("0.1.3-dev.4", "0.1.2") shouldBe 1
		order("0.1.2", "0.1.3-dev.4") shouldBe -1
		order("0.1.3-dev.4", "0.1.3") shouldBe -1
		order("0.1.3-dev.98", "0.1.3") shouldBe -1
		order("0.1.10-dev.1", "0.1.9") shouldBe 1
		order("0.2.0-dev.1", "0.1.9") shouldBe 1
	}

	// Builds made without JELLYFIN_VERSION get the version 0.0.0-dev.1
	test("A local build is older than any release") {
		order("0.0.0-dev.1", "0.0.1") shouldBe -1
		order("0.0.0-dev.1", "0.1.2") shouldBe -1
	}

	test("Pre-releases are compared part by part") {
		order("0.1.3-dev.9", "0.1.3-dev.10") shouldBe -1
		order("0.1.3-dev.10", "0.1.3-dev.9") shouldBe 1
		order("0.1.3-beta.2", "0.1.3-dev.1") shouldBe -1
		order("0.1.3-beta", "0.1.3-beta.1") shouldBe -1
	}
})
