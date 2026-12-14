package org.jellyfin.androidtv.ui.settings

import android.view.KeyEvent
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.mockk
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.preference.LibraryPreferences
import org.jellyfin.androidtv.preference.LiveTvPreferences
import org.jellyfin.androidtv.preference.SystemPreferences
import org.jellyfin.androidtv.preference.TelemetryPreferences
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.UserSettingPreferences
import org.jellyfin.androidtv.preference.constant.AppTheme
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.preference.constant.NextUpBehavior
import org.jellyfin.androidtv.servertest.createTestContext
import org.jellyfin.androidtv.ui.home.looks.shared.LookUser
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentRepositoryImpl
import org.jellyfin.preference.Preference
import org.jellyfin.sdk.api.client.ApiClient
import java.util.UUID

/**
 * The real preference stores, on preferences kept in memory and without a server.
 */
private class SettingsFixture {
	private val context = createTestContext()
	private val api = mockk<ApiClient>(relaxed = true)

	val user = UserPreferences(context)
	val userSettings = UserSettingPreferences(context)
	val authentication = AuthenticationPreferences(context)
	val telemetry = TelemetryPreferences(context)
	val system = SystemPreferences(context)
	val liveTv = LiveTvPreferences(api)
	val library = LibraryPreferences("movies", api)
	val stores = SettingsStores(user, userSettings, authentication, telemetry, system, liveTv, MediaSegmentRepositoryImpl(user, api))
	val definitions = SettingsDefinitions(stores)

	fun page(category: SettingsCategory, data: SettingsData = signedIn()) = definitions.page(category, data)

	/**
	 * Every page: the categories, and the pages opened from them with everything loaded.
	 */
	fun allPages(data: SettingsData): List<SettingsBuild> = buildList {
		SettingsCategory.entries.forEach { add(page(it, data)) }
		data.libraries.forEach { add(checkNotNull(definitions.subPage(SettingsRoute.Library(it.id), data, library, true))) }
		add(checkNotNull(definitions.subPage(SettingsRoute.LiveTvGuide, data, null, true)))
		data.servers.forEach { server ->
			add(checkNotNull(definitions.subPage(SettingsRoute.Server(server.id), data, null, true)))
			server.accounts.forEach { account ->
				add(checkNotNull(definitions.subPage(SettingsRoute.Account(server.id, account.id), data, null, true)))
			}
		}
	}
}

private val serverId = UUID(0, 1)
private val userId = UUID(0, 2)

private fun signedIn(tv: Boolean = true) = SettingsData(
	device = SettingsDevice(version = "test", model = "Test TV", tv = tv, sdk = 34),
	user = LookUser(userId, "Test user"),
	serverName = "Test server",
	libraries = listOf(
		SettingsLibrary(UUID(0, 3), "Movies", "movies", gridView = true, viewSelection = true, liveTv = false),
		SettingsLibrary(UUID(0, 4), "Live TV", "livetv", gridView = true, viewSelection = false, liveTv = true),
	),
	servers = listOf(
		SettingsServer(
			id = serverId,
			name = "Test server",
			address = "http://test.invalid",
			accounts = listOf(SettingsAccount(userId, serverId, "Test user", lastUsed = 0, signedIn = true, current = true)),
		),
	),
	bitrates = listOf("200", "120", "0.42"),
)

private val signedOut = signedIn().copy(user = null, serverName = null, libraries = emptyList())

/**
 * The item that changes [preference].
 */
private fun SettingsBuild.itemFor(preference: Preference<*>): SettingItem {
	val id = handlers.entries.single { preference.key in it.value.keys }.key
	return page.items.single { it.id == id }
}

private fun SettingsBuild.item(id: String) = page.items.single { it.id == id }

private fun SettingsBuild.has(preference: Preference<*>) = handlers.values.any { preference.key in it.keys }

/**
 * What the old settings screens change, that the new pages should change too.
 */
private fun SettingsFixture.oldScreenSettings(): List<Preference<*>> = listOf(
	UserPreferences.ac3Enabled, UserPreferences.appLanguage, UserPreferences.appTheme, UserPreferences.assDirectPlay,
	UserPreferences.audioBehaviour, UserPreferences.audioNightMode, UserPreferences.backdropDimmingIntensity,
	UserPreferences.backdropEnabled, UserPreferences.backdropFadingIntensity, UserPreferences.carouselIncludeSeries,
	UserPreferences.carouselSortBy, UserPreferences.cinemaModeEnabled, UserPreferences.debuggingEnabled,
	UserPreferences.defaultAudioLanguage, UserPreferences.defaultRatingType, UserPreferences.defaultSubtitleLanguage,
	UserPreferences.diskCacheSizeMb, UserPreferences.dpadSkipWhenHidden, UserPreferences.genreSortBy,
	UserPreferences.hardwareAccelerationEnabled, UserPreferences.homeNextUpMaxDays, UserPreferences.homeStyle,
	UserPreferences.imageQuality, UserPreferences.launcherChannelsEnabled, UserPreferences.launcherThumbnailsEnabled,
	UserPreferences.liveTvDirectPlayEnabled, UserPreferences.maxBitrate, UserPreferences.mediaManagementEnabled,
	UserPreferences.mediaQueuingEnabled, UserPreferences.nextUpBehavior, UserPreferences.nextUpTimeout,
	UserPreferences.pgsDirectPlay, UserPreferences.playbackRewriteVideoEnabled, UserPreferences.playerControlsHideDuration,
	UserPreferences.playerZoomMode, UserPreferences.playIntro, UserPreferences.playIntroOnStart,
	UserPreferences.preferExoPlayerFfmpeg,
	UserPreferences.premieresEnabled, UserPreferences.refreshRateSwitchingBehavior, UserPreferences.resumeSubtractDuration,
	UserPreferences.screensaverAgeRatingMax, UserPreferences.screensaverAgeRatingRequired,
	UserPreferences.screensaverInAppEnabled, UserPreferences.screensaverInAppTimeout, UserPreferences.screensaverSortBy,
	UserPreferences.seriesThumbnailsEnabled, UserPreferences.shortcutAudioTrack, UserPreferences.shortcutSubtitleTrack,
	UserPreferences.showResolutionBadge, UserPreferences.skipCommentaryTracks, UserPreferences.skipDuration,
	UserPreferences.snowfallEnabled, UserPreferences.stillWatchingBehavior, UserPreferences.subtitleTextStrokeColor,
	UserPreferences.subtitlesBackgroundColor, UserPreferences.subtitlesTextColor, UserPreferences.subtitlesTextSize,
	UserPreferences.subtitlesTextWeightValue, UserPreferences.trickPlayEnabled, UserPreferences.useExternalPlayer,
	UserPreferences.videoStartDelay, UserPreferences.watchedIndicatorBehavior,
	// The old screens change it through the media segment repository
	UserPreferences.mediaSegmentActions,
	userSettings.homesection0, userSettings.homesection1, userSettings.homesection2, userSettings.homesection3,
	userSettings.homesection4, userSettings.homesection5, userSettings.homesection6, userSettings.homesection7,
	userSettings.homesection8, userSettings.homesection9, userSettings.showActionAdventureRow, userSettings.showActionRow,
	userSettings.showAnimationRow, userSettings.showCollectionsRow, userSettings.showComedyRow,
	userSettings.showDocumentaryRow, userSettings.showFamilyRow, userSettings.showFantasyRow, userSettings.showHistoryRow,
	userSettings.showHorrorRow, userSettings.showLiveTvButton, userSettings.showMusicRow, userSettings.showMusicVideosRow,
	userSettings.showMysteryRow, userSettings.showRandomButton, userSettings.showRealityRow, userSettings.showRomanceRow,
	userSettings.showSciFiRow, userSettings.showSuggestedMoviesRow, userSettings.showThrillerRow, userSettings.showWarRow,
	userSettings.skipForwardLength, userSettings.themeSongsArchiveFallback, userSettings.themeSongsEnabled,
	userSettings.themeSongsEpisodes, userSettings.themeSongsMovies, userSettings.themeSongsSeries,
	userSettings.themesongvolume, userSettings.useClassicHomeScreen, userSettings.useExtraSmallMediaFolders,
	AuthenticationPreferences.alwaysAuthenticate, AuthenticationPreferences.autoLoginServerId,
	AuthenticationPreferences.autoLoginUserBehavior, AuthenticationPreferences.autoLoginUserId, AuthenticationPreferences.sortBy,
	TelemetryPreferences.crashReportEnabled, TelemetryPreferences.crashReportIncludeLogs,
	SystemPreferences.disableUiModeWarning, SystemPreferences.liveTvGuideFilterKids, SystemPreferences.liveTvGuideFilterMovies,
	SystemPreferences.liveTvGuideFilterNews, SystemPreferences.liveTvGuideFilterPremiere,
	SystemPreferences.liveTvGuideFilterSeries, SystemPreferences.liveTvGuideFilterSports,
	LiveTvPreferences.channelOrder, LiveTvPreferences.colorCodeGuide, LiveTvPreferences.favsAtTop,
	LiveTvPreferences.showHDIndicator, LiveTvPreferences.showLiveIndicator, LiveTvPreferences.showNewIndicator,
	LiveTvPreferences.showPremiereIndicator, LiveTvPreferences.showRepeatIndicator,
	LibraryPreferences.enableSmartScreen, LibraryPreferences.gridDirection, LibraryPreferences.imageType,
	LibraryPreferences.posterSize, LibraryPreferences.showItemTitlesOnFocus,
)

/**
 * Settings of the old screens that the new pages leave out on purpose, with the reason.
 */
private fun SettingsFixture.droppedSettings(): Map<Preference<*>, String> = buildMap {
	put(UserPreferences.backdropDimmingIntensity, "Nothing reads it")
	put(UserPreferences.playbackRewriteVideoEnabled, "Nothing reads it")
	put(UserPreferences.premieresEnabled, "Nothing reads it")
	put(LiveTvPreferences.showLiveIndicator, "The guide doesn't read it")
	put(UserPreferences.snowfallEnabled, "Snow on the featured carousel of the Classic home")
	listOf(
		userSettings.homesection0, userSettings.homesection1, userSettings.homesection2, userSettings.homesection3,
		userSettings.homesection4, userSettings.homesection5, userSettings.homesection6, userSettings.homesection7,
		userSettings.homesection8, userSettings.homesection9,
	).forEach { put(it, "The sections of the Classic home") }
	put(userSettings.useClassicHomeScreen, "A layout of the Classic home")
	put(userSettings.useExtraSmallMediaFolders, "The library row of the Classic home")
	put(userSettings.showLiveTvButton, "A button in the toolbar of the Classic home")
	put(userSettings.showRandomButton, "A button in the toolbar of the Classic home")
	put(userSettings.showMusicVideosRow, "A row of the Classic home only")
	put(userSettings.showCollectionsRow, "A row of the Classic home only")
	put(userSettings.showMusicRow, "A row of the Classic home only")
	listOf(
		SystemPreferences.liveTvGuideFilterKids, SystemPreferences.liveTvGuideFilterMovies, SystemPreferences.liveTvGuideFilterNews,
		SystemPreferences.liveTvGuideFilterPremiere, SystemPreferences.liveTvGuideFilterSeries,
		SystemPreferences.liveTvGuideFilterSports,
	).forEach { put(it, "The guide sets its filters in a menu of its own") }
}

/**
 * Settings the old screens don't change, that the new pages do, with the reason.
 */
private fun SettingsFixture.addedSettings(): Map<Preference<*>, String> = mapOf(
	UserPreferences.clockBehavior to "The clock of the looks, which no screen could change",
	userSettings.skipBackLength to "The player reads it, but no screen could change it",
	UserPreferences.lookVideoPreviews to "The video previews of the looks, new with them",
	UserPreferences.lookPreviewSound to "The sound of the video previews, new with them",
	UserPreferences.lookPreviewVolume to "The volume of the video previews, new with them",
)

class SettingsDefinitionsTests : FunSpec({
	test("Every category has items") {
		val fixture = SettingsFixture()
		SettingsCategory.entries.forEach { category ->
			fixture.page(category).page.items.isNotEmpty() shouldBe true
		}
	}

	test("The pages change the settings of the old screens, without the ones left out and with the new ones") {
		val fixture = SettingsFixture()
		val bound = fixture.allPages(signedIn(tv = false)).flatMap { build -> build.handlers.values.flatMap { it.keys } }.toSet()
		val dropped = fixture.droppedSettings()
		val added = fixture.addedSettings()

		// Every dropped or added setting needs a reason
		(dropped.values + added.values).filter { it.isBlank() }.shouldBeEmpty()
		bound shouldBe (fixture.oldScreenSettings() - dropped.keys + added.keys).map { it.key }.toSet()
	}

	test("Picking the chosen option of a choice or flipping a toggle twice changes nothing") {
		val fixture = SettingsFixture()
		val data = signedIn(tv = false)
		fixture.allPages(data).forEach { build ->
			build.page.items.forEach { item ->
				when (val handler = build.handlers[item.id]) {
					is SettingHandler.Choice -> {
						val chosen = (item as SettingItem.Choice).options.singleOrNull { it.selected }
						if (chosen != null) handler.pick(chosen.id) shouldBe SettingOutcome.Done
					}

					is SettingHandler.Toggle -> {
						val before = handler.binding.get()
						handler.binding.set(!before)
						handler.binding.set(before)
						handler.binding.get() shouldBe before
					}

					else -> Unit
				}
			}
		}
		fixture.allPages(data).map { it.page } shouldBe SettingsFixture().allPages(data).map { it.page }
	}

	test("The next episode items follow automatic playback") {
		val fixture = SettingsFixture()
		fixture.user[UserPreferences.mediaQueuingEnabled] = false
		var page = fixture.page(SettingsCategory.PLAYBACK)
		page.itemFor(UserPreferences.nextUpBehavior).enabled shouldBe false
		page.itemFor(UserPreferences.nextUpTimeout).enabled shouldBe false
		page.itemFor(UserPreferences.stillWatchingBehavior).enabled shouldBe false

		fixture.user[UserPreferences.mediaQueuingEnabled] = true
		fixture.user[UserPreferences.nextUpBehavior] = NextUpBehavior.DISABLED
		page = fixture.page(SettingsCategory.PLAYBACK)
		page.itemFor(UserPreferences.nextUpBehavior).enabled shouldBe true
		page.itemFor(UserPreferences.nextUpTimeout).enabled shouldBe false
		page.itemFor(UserPreferences.stillWatchingBehavior).enabled shouldBe true
	}

	test("The subtitle background opacity needs a background") {
		val fixture = SettingsFixture()
		fixture.user[UserPreferences.subtitlesBackgroundColor] = 0x00FFFFFFL
		fixture.page(SettingsCategory.SUBTITLES).item("subtitles_background_opacity").enabled shouldBe false

		fixture.user[UserPreferences.subtitlesBackgroundColor] = 0xFF000000L
		fixture.page(SettingsCategory.SUBTITLES).item("subtitles_background_opacity").enabled shouldBe true
	}

	test("The theme music options need theme music") {
		val fixture = SettingsFixture()
		val options = with(fixture.userSettings) {
			listOf(themesongvolume, themeSongsMovies, themeSongsSeries, themeSongsEpisodes, themeSongsArchiveFallback)
		}

		fixture.userSettings[fixture.userSettings.themeSongsEnabled] = false
		var page = fixture.page(SettingsCategory.LIBRARIES)
		options.forEach { page.itemFor(it).enabled shouldBe false }

		fixture.userSettings[fixture.userSettings.themeSongsEnabled] = true
		page = fixture.page(SettingsCategory.LIBRARIES)
		options.forEach { page.itemFor(it).enabled shouldBe true }
	}

	test("Logs in crash reports need crash reports") {
		val fixture = SettingsFixture()
		fixture.telemetry[TelemetryPreferences.crashReportEnabled] = false
		fixture.page(SettingsCategory.ADVANCED).itemFor(TelemetryPreferences.crashReportIncludeLogs).enabled shouldBe false

		fixture.telemetry[TelemetryPreferences.crashReportEnabled] = true
		fixture.page(SettingsCategory.ADVANCED).itemFor(TelemetryPreferences.crashReportIncludeLogs).enabled shouldBe true
	}

	test("Automatic sign-in can't be changed while the password is always asked") {
		val fixture = SettingsFixture()
		fixture.authentication[AuthenticationPreferences.alwaysAuthenticate] = true
		fixture.page(SettingsCategory.ACCOUNT).itemFor(AuthenticationPreferences.autoLoginUserBehavior).enabled shouldBe false

		fixture.authentication[AuthenticationPreferences.alwaysAuthenticate] = false
		fixture.page(SettingsCategory.ACCOUNT).itemFor(AuthenticationPreferences.autoLoginUserBehavior).enabled shouldBe true
	}

	test("The profile and always asking the password need someone signed in") {
		val fixture = SettingsFixture()
		fixture.definitions.categories(signedIn()) shouldContain SettingsCategory.PROFILE
		fixture.page(SettingsCategory.ACCOUNT).has(AuthenticationPreferences.alwaysAuthenticate) shouldBe true

		fixture.definitions.categories(signedOut) shouldNotContain SettingsCategory.PROFILE
		fixture.page(SettingsCategory.ACCOUNT, signedOut).has(AuthenticationPreferences.alwaysAuthenticate) shouldBe false
	}

	test("The warning about the device only shows on devices that aren't TVs") {
		val fixture = SettingsFixture()
		fixture.page(SettingsCategory.ADVANCED, signedIn(tv = true)).has(SystemPreferences.disableUiModeWarning) shouldBe false
		fixture.page(SettingsCategory.ADVANCED, signedIn(tv = false)).has(SystemPreferences.disableUiModeWarning) shouldBe true
	}

	test("The look sets its theme, and Classic puts back the default theme") {
		val fixture = SettingsFixture()
		val home = fixture.page(SettingsCategory.HOME)
		val look = home.itemFor(UserPreferences.homeStyle).shouldBeInstanceOf<SettingItem.Choice>()
		val handler = home.handlers.getValue(look.id).shouldBeInstanceOf<SettingHandler.Choice>()
		fun pick(style: HomeStyle) = handler.pick(look.options.single { it.label == SettingText.Res(style.nameRes) }.id)

		pick(HomeStyle.LUMINA) shouldBe SettingOutcome.Done
		fixture.user[UserPreferences.homeStyle] shouldBe HomeStyle.LUMINA
		fixture.user[UserPreferences.appTheme] shouldBe AppTheme.LUMINA

		pick(HomeStyle.CLASSIC) shouldBe SettingOutcome.Done
		fixture.user[UserPreferences.homeStyle] shouldBe HomeStyle.CLASSIC
		fixture.user[UserPreferences.appTheme] shouldBe UserPreferences.appTheme.defaultValue
	}

	test("Classic keeps a theme that isn't one of a look") {
		val fixture = SettingsFixture()
		fixture.user[UserPreferences.appTheme] = AppTheme.EMERALD
		val home = fixture.page(SettingsCategory.HOME)
		val look = home.itemFor(UserPreferences.homeStyle).shouldBeInstanceOf<SettingItem.Choice>()
		val handler = home.handlers.getValue(look.id).shouldBeInstanceOf<SettingHandler.Choice>()

		handler.pick(look.options.single { it.label == SettingText.Res(HomeStyle.CLASSIC.nameRes) }.id)
		fixture.user[UserPreferences.appTheme] shouldBe AppTheme.EMERALD
	}

	test("Changing the language asks to restart first") {
		val fixture = SettingsFixture()
		val appearance = fixture.page(SettingsCategory.APPEARANCE)
		val language = appearance.itemFor(UserPreferences.appLanguage).shouldBeInstanceOf<SettingItem.Choice>()
		val handler = appearance.handlers.getValue(language.id).shouldBeInstanceOf<SettingHandler.Choice>()
		val other = language.options.first { !it.selected }
		val before = fixture.user[UserPreferences.appLanguage]

		val outcome = handler.pick(other.id).shouldBeInstanceOf<SettingOutcome.Ask>()
		outcome.command.shouldBeInstanceOf<SettingsCommand.ChangeLanguage>()
		// Nothing changes until the question is answered
		fixture.user[UserPreferences.appLanguage] shouldBe before
	}

	test("Sliders move in steps within their range") {
		snapSlider(position = 12, min = 0, max = 30, step = 5) shouldBe 10
		snapSlider(position = 13, min = 0, max = 30, step = 5) shouldBe 15
		snapSlider(position = -5, min = 0, max = 30, step = 5) shouldBe 0
		snapSlider(position = 99, min = 0, max = 30, step = 5) shouldBe 30
		snapSlider(position = 260, min = 25, max = 250, step = 25) shouldBe 250

		val slider = SettingItem.Slider("slider", SettingText.Raw("Slider"), 25, 25, 250, 25, SettingText.Raw("25"))
		slider.stepped(forward = false) shouldBe 25
		slider.stepped(forward = true) shouldBe 50
		slider.copy(position = 250).stepped(forward = true) shouldBe 250
	}

	test("Buttons that move focus, select or leave can't be assigned") {
		listOf(
			KeyEvent.KEYCODE_BACK,
			KeyEvent.KEYCODE_HOME,
			KeyEvent.KEYCODE_DPAD_CENTER,
			KeyEvent.KEYCODE_DPAD_LEFT,
			KeyEvent.KEYCODE_ENTER,
			KeyEvent.KEYCODE_VOLUME_UP,
			KeyEvent.KEYCODE_UNKNOWN,
		).forEach { isAssignableKey(it) shouldBe false }

		listOf(
			KeyEvent.KEYCODE_CAPTIONS,
			KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK,
			KeyEvent.KEYCODE_PROG_RED,
			KeyEvent.KEYCODE_1,
		).forEach { isAssignableKey(it) shouldBe true }
	}
})
