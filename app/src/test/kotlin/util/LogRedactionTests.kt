package org.jellyfin.androidtv.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val TOKEN = "test-access-token"
private const val MASK = LogRedaction.MASK

class LogRedactionTests : FunSpec({
	test("Messages without tokens are unchanged") {
		val message = "Video path set to: https://jellyfin.example/Videos/1/stream?static=true&mediaSourceId=1"
		LogRedaction.redact(message) shouldBe message
		LogRedaction.redact("Sending key KEYCODE_DPAD_CENTER") shouldBe "Sending key KEYCODE_DPAD_CENTER"
		LogRedaction.redact("") shouldBe ""
	}

	test("Tokens in URLs are masked") {
		LogRedaction.redact("Video path set to: https://jellyfin.example/Videos/1/stream?static=true&api_key=$TOKEN") shouldBe
			"Video path set to: https://jellyfin.example/Videos/1/stream?static=true&api_key=$MASK"
		LogRedaction.redact("https://jellyfin.example/Videos/1/stream?ApiKey=$TOKEN&static=true") shouldBe
			"https://jellyfin.example/Videos/1/stream?ApiKey=$MASK&static=true"
		LogRedaction.redact("http://jellyfin.example:8096/Audio/1/stream?access_token=$TOKEN#t=10") shouldBe
			"http://jellyfin.example:8096/Audio/1/stream?access_token=$MASK#t=10"
		LogRedaction.redact("/Items?X-Emby-Token=$TOKEN") shouldBe "/Items?X-Emby-Token=$MASK"
	}

	test("Every token in a message is masked") {
		LogRedaction.redact("Subtitles: [https://a.example/1.srt?api_key=$TOKEN, https://a.example/2.srt?api_key=$TOKEN]") shouldBe
			"Subtitles: [https://a.example/1.srt?api_key=$MASK, https://a.example/2.srt?api_key=$MASK]"
	}

	test("Tokens in authorization headers are masked") {
		LogRedaction.redact("""Authorization: MediaBrowser Client="Dune", DeviceId="abc", Version="1.0", Token="$TOKEN"""") shouldBe
			"""Authorization: MediaBrowser Client="Dune", DeviceId="abc", Version="1.0", Token="$MASK""""
		LogRedaction.redact("X-Emby-Token: $TOKEN") shouldBe "X-Emby-Token: $MASK"
		LogRedaction.redact("x-mediabrowser-token:$TOKEN, next") shouldBe "x-mediabrowser-token:$MASK, next"
	}

	test("Tokens in JSON are masked") {
		LogRedaction.redact("""{"User":{"Name":"a"},"AccessToken":"$TOKEN","ServerId":"b"}""") shouldBe
			"""{"User":{"Name":"a"},"AccessToken":"$MASK","ServerId":"b"}"""
		LogRedaction.redact("""{"access_token": "$TOKEN"}""") shouldBe """{"access_token": "$MASK"}"""
	}

	test("Tokens in stack traces are masked") {
		val message = "Playback failed\njava.io.IOException: Unable to open https://a.example/stream?api_key=$TOKEN\n\tat a.b.C.d(C.kt:1)"
		LogRedaction.redact(message) shouldBe
			"Playback failed\njava.io.IOException: Unable to open https://a.example/stream?api_key=$MASK\n\tat a.b.C.d(C.kt:1)"
	}
})
