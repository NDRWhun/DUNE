package org.jellyfin.androidtv.servertest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import org.jellyfin.androidtv.ui.avatar.setUserImage
import org.jellyfin.androidtv.ui.home.looks.shared.toLookUser
import org.jellyfin.androidtv.util.apiclient.JellyfinImageSource
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.primaryImage
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.userApi
import java.io.File

/**
 * The avatar picker saves the picked avatar as the user's profile picture, and the looks load it from the address
 * of user pictures. The app's user isn't an administrator: users change their own picture.
 */
class ServerAvatarTests : FunSpec({
	val httpClient = ServerTestEnvironment.httpClient
	lateinit var api: ApiClient

	beforeSpec {
		ServerTestEnvironment.setUp()
		api = ServerTestEnvironment.createUserApi()
	}

	test("An illustrated avatar becomes the user's picture, and removing it leaves none") {
		// The fox, as the app uploads it. Gradle runs the tests in the app folder.
		val avatar = listOf("src/main/res", "app/src/main/res")
			.map { folder -> File(folder, "drawable-nodpi/look_avatar_fox.webp") }
			.first { file -> file.exists() }
			.readBytes()

		val before by api.userApi.getCurrentUser()
		before.primaryImageTag.shouldBeNull()

		api.setUserImage(before.id, avatar, "image/webp")

		val user by api.userApi.getCurrentUser()
		val image = user.primaryImage.shouldNotBeNull()
		image.source shouldBe JellyfinImageSource.USER
		user.toLookUser().avatar shouldBe image

		val url = image.getUrl(api)
		url shouldContain "/UserImage"
		LegacySignInGuard.check(url).shouldBeEmpty()
		httpClient.get(url).use { response ->
			response.code shouldBe 200
			response.header("Content-Type").orEmpty() shouldStartWith "image/"
		}

		api.imageApi.deleteUserImage(user.id)
		val after by api.userApi.getCurrentUser()
		after.primaryImageTag.shouldBeNull()
	}
})
