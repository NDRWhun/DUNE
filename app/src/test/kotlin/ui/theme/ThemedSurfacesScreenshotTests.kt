package org.jellyfin.androidtv.ui.theme

import android.app.AlertDialog
import android.app.Application
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.annotation.StyleRes
import androidx.fragment.app.FragmentActivity
import androidx.leanback.preference.LeanbackPreferenceFragmentCompat
import androidx.leanback.preference.LeanbackSettingsFragmentCompat
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreference
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.jellyfin.androidtv.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper

/**
 * An activity in [theme], like the app's activities once they applied the chosen theme.
 */
class ThemedTestActivity : FragmentActivity() {
	companion object {
		@StyleRes
		var themeRes: Int = R.style.Theme_Jellyfin
		const val CONTENT_ID = 0x7f0f0001
	}

	lateinit var anchor: View

	override fun onCreate(savedInstanceState: Bundle?) {
		setTheme(themeRes)
		super.onCreate(savedInstanceState)
		anchor = TextView(this).apply { text = "Item details" }
		setContentView(FrameLayout(this).apply {
			id = CONTENT_ID
			addView(anchor, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.TOP))
		})
	}
}

/**
 * A settings screen like the old ones: a category, a switch, a choice and links.
 */
class SamplePreferencesFragment : LeanbackPreferenceFragmentCompat() {
	override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
		val context = preferenceManager.context
		preferenceScreen = preferenceManager.createPreferenceScreen(context).apply {
			title = "Customization"
			addPreference(PreferenceCategory(context).apply { title = "Browsing" })
			addPreference(SwitchPreference(context).apply {
				key = "sample_switch"
				title = "Show backdrops"
				summary = "Behind the details of an item"
				isChecked = true
			})
			addPreference(Preference(context).apply {
				title = "Theme"
				summary = "Lumina"
			})
			addPreference(CheckBoxPreference(context).apply {
				key = "sample_check"
				title = "Clock"
				isChecked = false
			})
			addPreference(Preference(context).apply {
				title = "Disabled setting"
				summary = "Can't be changed now"
				isEnabled = false
			})
		}
	}
}

class SampleSettingsFragment : LeanbackSettingsFragmentCompat() {
	override fun onPreferenceStartInitialScreen() = startPreferenceFragment(SamplePreferencesFragment())
	override fun onPreferenceStartFragment(caller: PreferenceFragmentCompat, pref: Preference) = false
	override fun onPreferenceStartScreen(caller: PreferenceFragmentCompat, pref: PreferenceScreen) = false
}

/**
 * The dialogs and popup menus of the old screens in each theme of a look, and in the default theme of the legacy
 * Classic look, saved in app/build/outputs/screenshots/themed.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class ThemedSurfacesScreenshotTests {
	private val themes = mapOf(
		"classic" to R.style.Theme_Jellyfin_MutedPurple,
		"ember" to R.style.Theme_Jellyfin_Ember,
		"lumina" to R.style.Theme_Jellyfin_Lumina,
		"nocturne" to R.style.Theme_Jellyfin_Nocturne,
	)

	private fun activity(@StyleRes theme: Int): ThemedTestActivity {
		ThemedTestActivity.themeRes = theme
		return Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
	}

	// The tests run in touch mode, where a button only takes focus when it may in touch mode too
	private fun View.focus() {
		isFocusableInTouchMode = true
		requestFocus()
	}

	@OptIn(ExperimentalRoborazziApi::class)
	private fun capture(name: String) {
		shadowOf(Looper.getMainLooper()).idle()
		captureScreenRoboImage("build/outputs/screenshots/themed/$name.png")
	}

	@Test
	fun dialogs() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		// Like the update dialogs: a builder without a theme of its own
		val dialog = AlertDialog.Builder(activity)
			.setTitle("Version 1.2.3 is available")
			.setMessage("Size: 42 MB\n\nFaster start, new avatars and fixes.")
			.setPositiveButton(R.string.update_install, null)
			.setNegativeButton(R.string.update_later, null)
			.show()
		dialog.getButton(AlertDialog.BUTTON_POSITIVE).focus()
		capture("dialog_$name")
		dialog.dismiss()

		// Like the dialogs of the details screen: the builder with AlertDialogTheme
		val themed = AlertDialog.Builder(activity, R.style.AlertDialogTheme)
			.setTitle("Mark as watched")
			.setMessage("Mark every episode of this season as watched?")
			.setPositiveButton(R.string.yes, null)
			.setNegativeButton(R.string.no, null)
			.show()
		themed.getButton(AlertDialog.BUTTON_NEGATIVE).focus()
		capture("alert_$name")
		themed.dismiss()

		// Like the exit question of the looks (the classic one keeps its own dialog)
		if (name != "classic") {
			val exit = androidx.appcompat.app.AlertDialog.Builder(activity, R.style.AlertDialogTheme)
				.setMessage(R.string.exit_app_message)
				.setPositiveButton(R.string.yes, null)
				.setNegativeButton(R.string.no, null)
				.show()
			exit.getButton(AlertDialog.BUTTON_NEGATIVE).focus()
			capture("exit_$name")
			exit.dismiss()
		}
	}

	@Test
	fun preferences() = mapOf(
		"classic" to R.style.Theme_Jellyfin_Preferences,
		"ember" to R.style.Theme_Jellyfin_Ember_Preferences,
		"lumina" to R.style.Theme_Jellyfin_Lumina_Preferences,
		"nocturne" to R.style.Theme_Jellyfin_Nocturne_Preferences,
	).forEach { (name, theme) ->
		val activity = activity(theme)
		activity.supportFragmentManager.beginTransaction()
			.replace(ThemedTestActivity.CONTENT_ID, SampleSettingsFragment())
			.commitNow()
		capture("preferences_$name")
	}

	@Test
	fun popupMenus() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val menu = PopupMenu(activity, activity.anchor, Gravity.END)
		listOf("Play from beginning", "Add to favorites", "Mark as watched", "Go to series").forEach { menu.menu.add(it) }
		menu.show()
		capture("menu_$name")
		menu.dismiss()
	}
}
