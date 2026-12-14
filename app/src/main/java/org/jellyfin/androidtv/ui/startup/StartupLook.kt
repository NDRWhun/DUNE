package org.jellyfin.androidtv.ui.startup

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.children
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.databinding.FragmentSelectServerBinding
import org.jellyfin.androidtv.databinding.FragmentServerAddBinding
import org.jellyfin.androidtv.databinding.FragmentServerBinding
import org.jellyfin.androidtv.databinding.FragmentUserLoginBinding
import org.jellyfin.androidtv.databinding.FragmentUserLoginCredentialsBinding
import org.jellyfin.androidtv.databinding.FragmentUserLoginQuickConnectBinding
import org.jellyfin.androidtv.ui.AsyncImageView
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.base.LookWidgets
import org.jellyfin.androidtv.util.dp

/**
 * The screens before the home screen (server and user selection, sign-in) in a look: the titles, text, buttons and
 * text fields of the look, and the user pictures in its shape and focus outline. The legacy Classic look doesn't use
 * it: callers check [LookViews.isLook]. The look comes from the app's settings, which work before anyone signed in
 * (a new install starts with Lumina).
 */
object StartupLook {
	/**
	 * The user selection screen.
	 */
	fun styleServer(binding: FragmentServerBinding) {
		val context = binding.root.context
		LookWidgets.styleTitle(binding.title, 28f)
		binding.title.letterSpacing = 0f

		binding.notification.apply {
			background = GradientDrawable().apply {
				setColor(LookViews.color(context, R.attr.surfaceElevatedBackground, Color.DKGRAY))
				cornerRadius = LookViews.dimension(context, R.attr.actionButtonRounding, 0f)
				setStroke(1.dp(context), LookViews.color(context, R.attr.accentColor, Color.WHITE))
			}
			LookWidgets.styleText(this, secondary = false)
		}
		LookWidgets.styleText(binding.noUsersWarning)
		LookWidgets.styleText(binding.loginDisclaimer)
		LookWidgets.styleButton(binding.addUserButton)
	}

	/**
	 * A user of the user selection screen (view_circular_user_profile): the picture in the look's shape with the
	 * look's focus outline, the name in its font, brighter with focus (see [focusUser]).
	 */
	fun styleUser(item: View) {
		val context = item.context
		val container = item.findViewById<ViewGroup>(R.id.profile_container)
		val picture = item.findViewById<AsyncImageView>(R.id.profile_image)
		val name = item.findViewById<TextView>(R.id.name)

		val rounded = LookViews.enumValue(context, R.attr.userAvatarShape, 0) == AVATAR_ROUNDED
		val radius = LookViews.dimension(context, R.attr.cardImageRounding, 0f)
		val border = 3.dp(context)
		// On the padding around the picture
		fun ring(color: Int) = GradientDrawable().apply {
			if (rounded) cornerRadius = radius + border else shape = GradientDrawable.OVAL
			setStroke(border, color)
		}
		container.background = StateListDrawable().apply {
			addState(intArrayOf(android.R.attr.state_focused), ring(LookViews.color(context, R.attr.focusBorderColor, Color.WHITE)))
			addState(intArrayOf(), ring(Color.TRANSPARENT))
		}

		if (rounded) {
			picture.circleCrop = false
			picture.clipToOutline = true
			picture.outlineProvider = object : ViewOutlineProvider() {
				override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
			}
		}

		name.apply {
			setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
			setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
			LookViews.applyBodyFont(this)
		}
		focusUser(item, false)
	}

	/**
	 * The name of a user with focus in the main text colour, the others in the supporting one.
	 */
	fun focusUser(item: View, focused: Boolean) {
		val name = item.findViewById<TextView>(R.id.name)
		name.setTextColor(LookViews.color(item.context, if (focused) R.attr.primaryTextColor else R.attr.secondaryTextColor, Color.WHITE))
	}

	/**
	 * The server selection screen. The server buttons style themselves (ServerButtonView).
	 */
	fun styleSelectServer(binding: FragmentSelectServerBinding) {
		listOf(binding.storedServersTitle, binding.discoveryTitle).forEach(::styleHeader)
		listOf(binding.welcomeContent, binding.appVersion, binding.discoveryNoneFound).forEach { LookWidgets.styleText(it) }
		LookWidgets.styleButton(binding.enterServerAddress)
		styleProgress(binding.discoveryProgressIndicator)
	}

	/**
	 * A server button (view_button_server) as an action button of the look.
	 */
	fun styleServerButton(root: View, name: TextView, details: List<TextView>, icon: android.widget.ImageView, progress: ProgressBar) {
		val context = root.context
		root.background = LookWidgets.actionButtonBackground(context)
		val content = LookWidgets.actionButtonContent(context)
		name.setTextColor(content)
		LookViews.applyFont(name, R.attr.lookTitleFont)
		details.forEach {
			it.setTextColor(content)
			LookViews.applyBodyFont(it)
		}
		LookWidgets.styleIcon(icon)
		styleProgress(progress)
	}

	/**
	 * The sign-in screen around the sign-in method.
	 */
	fun styleUserLogin(binding: FragmentUserLoginBinding) {
		LookWidgets.styleTitle(binding.title, 30f)
		LookWidgets.styleText(binding.subtitle)
		binding.actions.children.forEach {
			when (it) {
				is Button -> LookWidgets.styleButton(it)
				is TextView -> LookWidgets.styleText(it)
			}
		}
	}

	fun styleCredentials(binding: FragmentUserLoginCredentialsBinding) {
		listOf(binding.usernameLabel, binding.passwordLabel).forEach { LookWidgets.styleText(it) }
		listOf(binding.username, binding.password).forEach(LookWidgets::styleInput)
		LookWidgets.styleButton(binding.confirm)
		LookWidgets.styleText(binding.error, secondary = false)
	}

	fun styleQuickConnect(binding: FragmentUserLoginQuickConnectBinding) {
		binding.root.children.filterIsInstance<TextView>().forEach { LookWidgets.styleText(it, secondary = false) }
		LookWidgets.styleTitle(binding.quickConnectCode, 48f)
		binding.quickConnectCode.letterSpacing = 0.1f
		styleProgress(binding.loading)
	}

	fun styleServerAdd(binding: FragmentServerAddBinding) {
		LookWidgets.styleTitle(binding.title, 30f)
		LookWidgets.styleText(binding.addressLabel)
		LookWidgets.styleInput(binding.address)
		LookWidgets.styleButton(binding.confirm)
		LookWidgets.styleText(binding.error, secondary = false)
	}

	private fun styleHeader(header: TextView) {
		header.setTextColor(LookViews.color(header.context, R.attr.rowHeaderTextColor, Color.WHITE))
		LookViews.applyTitleFont(header)
	}

	private fun styleProgress(progress: ProgressBar) {
		val color = ColorStateList.valueOf(LookViews.color(progress.context, R.attr.progressPrimary, Color.WHITE))
		progress.indeterminateTintList = color
		progress.progressTintList = color
	}

	private const val AVATAR_ROUNDED = 1
}
