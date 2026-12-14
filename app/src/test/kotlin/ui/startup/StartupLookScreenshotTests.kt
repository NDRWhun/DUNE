package org.jellyfin.androidtv.ui.startup

import android.app.Application
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.StyleRes
import androidx.recyclerview.widget.RecyclerView
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.databinding.FragmentSelectServerBinding
import org.jellyfin.androidtv.databinding.FragmentServerBinding
import org.jellyfin.androidtv.databinding.FragmentUserLoginBinding
import org.jellyfin.androidtv.databinding.FragmentUserLoginCredentialsBinding
import org.jellyfin.androidtv.ui.AsyncImageView
import org.jellyfin.androidtv.ui.ServerButtonView
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.startup.fragment.SelectServerFragment
import org.jellyfin.androidtv.ui.theme.ThemedTestActivity
import org.jellyfin.androidtv.util.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.util.UUID

/**
 * The screens before the home screen (user selection, server selection and sign-in) in each look and in a theme of
 * the legacy Classic look, saved in app/build/outputs/screenshots/startup. The screens are their layouts, styled like
 * their fragments do it, without the services of the app.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class StartupLookScreenshotTests {
	private val themes = mapOf(
		"classic" to R.style.Theme_Jellyfin_MutedPurple,
		"ember" to R.style.Theme_Jellyfin_Ember,
		"lumina" to R.style.Theme_Jellyfin_Lumina,
		"nocturne" to R.style.Theme_Jellyfin_Nocturne,
	)

	private val palettes = listOf(
		0xFFC0392B to 0xFFE07A5F,
		0xFF1D3557 to 0xFF457B9D,
		0xFF2E8B57 to 0xFF8AA29E,
		0xFF5B3A8C to 0xFFD4A373,
	)

	private fun activity(@StyleRes theme: Int): ThemedTestActivity {
		ThemedTestActivity.themeRes = theme
		InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
		return Robolectric.buildActivity(ThemedTestActivity::class.java).setup().get()
	}

	private fun content(activity: ThemedTestActivity) = activity.findViewById<FrameLayout>(ThemedTestActivity.CONTENT_ID).apply {
		removeAllViews()
	}

	@OptIn(ExperimentalRoborazziApi::class)
	private fun capture(activity: ThemedTestActivity, name: String) {
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
		// The fades of the button backgrounds don't run in the tests
		activity.window.decorView.jumpDrawablesToCurrentState()
		captureScreenRoboImage("build/outputs/screenshots/startup/$name.png")
	}

	/**
	 * The users of the user selection screen, like its adapter shows them.
	 */
	private class UserAdapter(private val names: List<String>, private val pictures: List<Pair<Long, Long>>) :
		RecyclerView.Adapter<RecyclerView.ViewHolder>() {
		override fun getItemCount() = names.size

		override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
			val view = LayoutInflater.from(parent.context).inflate(R.layout.view_circular_user_profile, parent, false)
			if (LookViews.isLook(parent.context)) StartupLook.styleUser(view)
			return object : RecyclerView.ViewHolder(view) {}
		}

		override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
			val view = holder.itemView
			view.findViewById<TextView>(R.id.name).text = names[position]
			val picture = view.findViewById<AsyncImageView>(R.id.profile_image)
			// No image loading in the tests: the shape the image loader would give the picture
			picture.setImageDrawable(GradientDrawable(
				GradientDrawable.Orientation.TL_BR,
				pictures[position].let { (from, to) -> intArrayOf(from.toInt(), to.toInt()) },
			).apply { if (picture.circleCrop) shape = GradientDrawable.OVAL })
			view.findViewById<View>(R.id.profile_container).setOnFocusChangeListener { _, hasFocus ->
				view.scaleX = if (hasFocus) 1.05f else 1f
				view.scaleY = if (hasFocus) 1.05f else 1f
				if (LookViews.isLook(view.context)) StartupLook.focusUser(view, hasFocus)
			}
		}
	}

	@Test
	fun users() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val binding = FragmentServerBinding.inflate(LayoutInflater.from(activity), content(activity), true)
		if (LookViews.isLook(activity)) StartupLook.styleServer(binding)

		binding.users.adapter = UserAdapter(listOf("Ada", "Grace", "Kids", "Guest"), palettes)
		binding.noUsersWarning.visibility = View.INVISIBLE
		binding.serverButton.apply {
			state = ServerButtonView.State.EDIT
			this.name = "Home server"
			address = "http://192.168.1.10:8096"
			version = "10.10.7"
		}
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		binding.users.getChildAt(1).findViewById<View>(R.id.profile_container).requestFocus()
		capture(activity, "users_$name")

		binding.serverButton.requestFocus()
		capture(activity, "users_server_$name")
	}

	@Test
	fun servers() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val binding = FragmentSelectServerBinding.inflate(LayoutInflater.from(activity), content(activity), true)
		if (LookViews.isLook(activity)) StartupLook.styleSelectServer(binding)

		val stored = SelectServerFragment.ServerAdapter()
		binding.storedServers.adapter = stored
		stored.items = listOf(
			SelectServerFragment.StatefulServer(server = Server(UUID.randomUUID(), "Home server", "http://192.168.1.10:8096", "10.10.7")),
			SelectServerFragment.StatefulServer(server = Server(UUID.randomUUID(), "Cabin", "https://media.example.org", "10.10.3")),
		)
		binding.storedServersTitle.visibility = View.VISIBLE
		binding.discoveryNoneFound.visibility = View.VISIBLE
		binding.discoveryProgressIndicator.visibility = View.GONE
		binding.appVersion.visibility = View.VISIBLE
		binding.appVersion.text = "DUNE 1.0.0"
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		binding.storedServers.getChildAt(0).requestFocus()
		capture(activity, "servers_$name")
	}

	@Test
	fun signIn() = themes.forEach { (name, theme) ->
		val activity = activity(theme)
		val root = content(activity)
		val login = FragmentUserLoginBinding.inflate(LayoutInflater.from(activity), root, true)
		if (LookViews.isLook(activity)) StartupLook.styleUserLogin(login)
		login.subtitle.text = "Connect to Home server"

		// The password method, where the page puts its methods
		val credentials = FragmentUserLoginCredentialsBinding.inflate(LayoutInflater.from(activity), root, false)
		root.addView(credentials.root, FrameLayout.LayoutParams(432.dp(activity), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
			marginStart = 48.dp(activity)
			topMargin = 140.dp(activity)
		})
		if (LookViews.isLook(activity)) StartupLook.styleCredentials(credentials)
		credentials.username.setText("Ada")
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
		credentials.password.requestFocus()
		capture(activity, "sign_in_$name")

		credentials.confirm.requestFocus()
		capture(activity, "sign_in_button_$name")
	}
}
