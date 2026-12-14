package org.jellyfin.androidtv.ui.livetv

import android.app.Application
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.annotation.StyleRes
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.auth.repository.UserRepositoryImpl
import org.jellyfin.androidtv.databinding.LiveTvGuideBinding
import org.jellyfin.androidtv.preference.LiveTvPreferences
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.GuideChannelHeader
import org.jellyfin.androidtv.ui.GuidePagingButton
import org.jellyfin.androidtv.ui.ProgramGridCell
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.theme.ThemedTestActivity
import org.jellyfin.androidtv.util.ImageHelper
import org.jellyfin.androidtv.util.dp
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID

/**
 * The TV guide and its programme popups in each look and in a theme of the legacy Classic look, saved in
 * app/build/outputs/screenshots/guide. The guide is its layout with channel and programme tiles, styled like the
 * guide does it, without the services of the app; the popups are their layouts with the buttons the popup adds.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class GuideLookScreenshotTests {
	private val themes = mapOf(
		"classic" to R.style.Theme_Jellyfin_MutedPurple,
		"ember" to R.style.Theme_Jellyfin_Ember,
		"lumina" to R.style.Theme_Jellyfin_Lumina,
		"nocturne" to R.style.Theme_Jellyfin_Nocturne,
	)

	private val start: LocalDateTime = LocalDateTime.of(2026, 12, 14, 20, 0)

	private lateinit var liveTvPreferences: LiveTvPreferences

	@Before
	fun startServices() {
		val context = ApplicationProvider.getApplicationContext<Application>()
		liveTvPreferences = LiveTvPreferences(mockk(relaxed = true))
		liveTvPreferences[LiveTvPreferences.colorCodeGuide] = true
		liveTvPreferences[LiveTvPreferences.showHDIndicator] = true
		liveTvPreferences[LiveTvPreferences.showNewIndicator] = true
		startKoin {
			modules(module {
				single { UserPreferences(context) }
				single { ImageLoader(context) }
				single { liveTvPreferences }
				single<UserRepository> { UserRepositoryImpl() }
				single<NavigationRepository> { mockk(relaxed = true) }
				single<ApiClient> { mockk(relaxed = true) }
				single<ImageHelper> { mockk(relaxed = true) }
			})
		}
	}

	@After
	fun stopServices() = stopKoin()

	private fun activity(@StyleRes theme: Int): ThemedTestActivity {
		ThemedTestActivity.themeRes = theme
		InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
		return Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
	}

	@OptIn(ExperimentalRoborazziApi::class)
	private fun capture(activity: ThemedTestActivity, name: String) {
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
		activity.window.decorView.jumpDrawablesToCurrentState()
		captureScreenRoboImage("build/outputs/screenshots/guide/$name.png")
	}

	private fun program(
		name: String,
		from: Int,
		minutes: Int,
		movie: Boolean = false,
		sports: Boolean = false,
		news: Boolean = false,
		kids: Boolean = false,
		series: Boolean = false,
		rating: String? = null,
		hd: Boolean = false,
	) = BaseItemDto(
		id = UUID.randomUUID(),
		type = BaseItemKind.PROGRAM,
		name = name,
		channelName = "Arrakis One",
		overview = "Spice harvesters race a sandstorm across the open desert while the crew decides who stays behind.",
		startDate = start.plusMinutes(from.toLong()),
		endDate = start.plusMinutes((from + minutes).toLong()),
		isMovie = movie,
		isSports = sports,
		isNews = news,
		isKids = kids,
		isSeries = series,
		officialRating = rating,
		isHd = hd,
	)

	private val channels = listOf(
		"Arrakis One" to listOf(
			program("Deep Desert Live", -30, 90, news = true, hd = true),
			program("Sandworm Season", 60, 60, series = true, rating = "TV-14"),
			program("The Long Night", 120, 120, movie = true, rating = "PG-13"),
		),
		"Caladan" to listOf(
			program("Ocean Weather", 0, 30, news = true),
			program("Sea Stories", 30, 90, series = true),
			program("Harbour Cup", 120, 120, sports = true, hd = true),
		),
		"Giedi Prime" to listOf(
			program("Arena Finals", 0, 120, sports = true, hd = true),
			program("Black Sun", 120, 120, movie = true, rating = "R"),
		),
		"Kaitain" to listOf(
			program("Little Sandriders", 0, 60, kids = true),
			program("Court Report", 60, 60, news = true),
			program("Imperial Gardens", 120, 60),
			program("Late Show", 180, 60, series = true),
		),
		"Ix" to listOf(
			program("Machines of Tomorrow", 0, 90, series = true),
			program("Night Lab", 90, 150),
		),
	)

	/**
	 * The guide with the second programme of the first channel focused, then a channel focused.
	 */
	@Test
	fun guide() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()
		val binding = LiveTvGuideBinding.inflate(LayoutInflater.from(activity), content, true)
		binding.channelsStatus.setTextColor(Color.GRAY)
		binding.filterStatus.setTextColor(Color.GRAY)
		val look = LookViews.isLook(activity)
		if (look) GuideLook.style(binding)
		binding.spinner.visibility = android.view.View.GONE

		val guide = mockk<LiveTvGuide>(relaxed = true)
		every { guide.getCurrentLocalStartDate() } returns start

		val rowHeight = LiveTvGuideFragment.GUIDE_ROW_HEIGHT_DP.dp(activity)
		val perMinute = LiveTvGuideFragment.GUIDE_ROW_WIDTH_PER_MIN_DP.dp(activity)

		// The timeline, like fillTimeLine
		for (hour in 0 until 4) {
			val time = TextView(activity)
			time.text = "${8 + hour}:00 PM"
			time.width = 60 * perMinute
			if (look) GuideLook.styleTime(time)
			binding.timeline.addView(time)
		}
		binding.displayDate.text = "Today"

		val cells = mutableListOf<ProgramGridCell>()
		val headers = mutableListOf<GuideChannelHeader>()
		channels.forEachIndexed { index, (channelName, programs) ->
			val channel = BaseItemDto(
				id = UUID.randomUUID(),
				type = BaseItemKind.TV_CHANNEL,
				name = channelName,
				number = "${index + 1}",
				userData = if (index == 1) UserItemDataDto(playbackPositionTicks = 0, playCount = 0, isFavorite = true, played = false, key = "", itemId = UUID.randomUUID()) else null,
			)
			val header = GuideChannelHeader(activity, guide, channel)
			header.layoutParams = ViewGroup.LayoutParams(160.dp(activity), rowHeight)
			binding.channels.addView(header)
			headers += header

			val row = LinearLayout(activity)
			row.orientation = LinearLayout.HORIZONTAL
			programs.forEach { program ->
				val visibleStart = maxOf(program.startDate!!, start)
				val minutes = Duration.between(visibleStart, program.endDate!!).toMinutes().toInt()
				val cell = ProgramGridCell(activity, guide, program, false)
				cell.layoutParams = ViewGroup.LayoutParams(minutes * perMinute, rowHeight)
				row.addView(cell)
				cells += cell
			}
			binding.programRows.addView(row)
		}
		binding.programRows.addView(GuidePagingButton(activity, guide, 5, "Load channels 6 - 10"))

		binding.title.text = "Sandworm Season"
		binding.summary.text = channels[0].second[1].overview
		binding.channelsStatus.text = "5 of 12 channels"
		binding.filterStatus.text = "No filters for 4 hours"
		binding.programImage.setImageDrawable(GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF3D2C1E.toInt(), 0xFFD4A373.toInt())))

		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		cells[1].requestFocus()
		capture(activity, "guide_$name")

		headers[2].requestFocus()
		capture(activity, "guide_channel_$name")
	}

	/**
	 * The programme popup with record buttons, and the recording options of a series.
	 */
	@Test
	fun popups() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val content = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID)
		content.removeAllViews()
		content.setBackgroundColor(Color.BLACK)
		val look = LookViews.isLook(activity)
		val program = channels[0].second[1]

		// The programme popup, like LiveProgramDetailPopup.setContent with the buttons of a series
		val popup = LayoutInflater.from(activity).inflate(R.layout.program_detail_popup, content, false) as RelativeLayout
		content.addView(popup, FrameLayout.LayoutParams(620.dp(activity), 400.dp(activity)).apply {
			leftMargin = 40.dp(activity)
			topMargin = 40.dp(activity)
		})
		if (look) GuideLook.stylePopup(popup)
		popup.findViewById<TextView>(R.id.title).text = program.name
		popup.findViewById<TextView>(R.id.summary).text = program.overview
		popup.findViewById<TextView>(R.id.recordLine).text = activity.getString(R.string.msg_will_record)
		val timeline = popup.findViewById<LinearLayout>(R.id.timeline)
		TvManager.setTimelineRow(activity, timeline, program)
		val buttons = popup.findViewById<LinearLayout>(R.id.buttonRow)
		var first: Button? = null
		listOf(R.string.lbl_cancel_recording, R.string.lbl_record_series, R.string.lbl_series_settings, R.string.lbl_tune_to_channel).forEach { label ->
			val button = Button(activity)
			button.text = activity.getString(label)
			button.setTextColor(Color.WHITE)
			button.setBackgroundResource(R.drawable.jellyfin_button)
			buttons.addView(button)
			if (first == null) first = button
		}
		val favorite = ImageButton(activity)
		favorite.setImageDrawable(ContextCompat.getDrawable(activity, R.drawable.ic_heart_red))
		favorite.setBackgroundResource(R.drawable.jellyfin_button)
		favorite.tag = true
		buttons.addView(favorite)
		if (look) {
			GuideLook.stylePopupTimeline(timeline)
			GuideLook.stylePopupButtons(buttons)
		}
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		first!!.isFocusableInTouchMode = true
		first!!.requestFocus()
		capture(activity, "program_popup_$name")

		// The recording options of a series, like RecordPopup
		content.removeAllViews()
		val record = LayoutInflater.from(activity).inflate(R.layout.new_program_record_popup, content, false) as RelativeLayout
		content.addView(record, FrameLayout.LayoutParams(620.dp(activity), 420.dp(activity)).apply {
			leftMargin = 40.dp(activity)
			topMargin = 40.dp(activity)
		})
		if (look) GuideLook.stylePopup(record)
		record.findViewById<TextView>(R.id.title).text = program.name
		val recordTimeline = record.findViewById<LinearLayout>(R.id.timeline)
		TvManager.setTimelineRow(activity, recordTimeline, program)
		if (look) GuideLook.stylePopupTimeline(recordTimeline)
		val options = listOf("On schedule", "1 minute", "5 minutes")
		listOf(R.id.prePadding, R.id.postPadding).forEach { id ->
			record.findViewById<android.widget.Spinner>(id).adapter =
				android.widget.ArrayAdapter(activity, android.R.layout.simple_spinner_item, options)
		}
		record.findViewById<android.widget.CheckBox>(R.id.onlyNew).isChecked = true
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		val ok = record.findViewById<Button>(R.id.okButton)
		ok.isFocusableInTouchMode = true
		ok.requestFocus()
		capture(activity, "record_popup_$name")
	}
}
