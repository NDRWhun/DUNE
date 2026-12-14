package org.jellyfin.androidtv.ui.playback

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.ImageButton
import androidx.core.view.children
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.databinding.FragmentAudioNowPlayingBinding
import org.jellyfin.androidtv.ui.base.LookViews
import org.jellyfin.androidtv.ui.base.LookWidgets
import org.jellyfin.androidtv.util.dp

/**
 * The music player screen (fragment_audio_now_playing) in a look: the artist and song in the look's title font, the
 * details and times in its supporting colour, round controls with the look's focus, and the album picture on a panel
 * of the look. The legacy Classic look doesn't use it.
 */
object AudioNowPlayingLook {
	@JvmStatic
	fun style(binding: FragmentAudioNowPlayingBinding) {
		val context = binding.root.context

		LookWidgets.styleTitle(binding.artistTitle, 34f)
		LookWidgets.styleTitle(binding.song, 24f)
		listOf(binding.genreRow, binding.album, binding.track, binding.counter).forEach { LookWidgets.styleText(it) }
		listOf(binding.currentPos, binding.remainingTime).forEach {
			LookWidgets.styleText(it)
			it.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
		}

		// The controls a little larger, play and pause the largest
		binding.buttonRow.children.filterIsInstance<ImageButton>().forEach { button ->
			LookWidgets.styleIconButton(button)
			val size = if (button.id == R.id.playPauseBtn) 48.dp(context) else 38.dp(context)
			val padding = if (button.id == R.id.playPauseBtn) 11.dp(context) else 8.dp(context)
			button.layoutParams = button.layoutParams.apply {
				width = size
				height = size
			}
			button.setPadding(padding, padding, padding, padding)
		}

		// The panel behind the album picture
		binding.posterPanel.background = GradientDrawable().apply {
			setColor(LookViews.color(context, R.attr.surfaceBackground, Color.DKGRAY))
			cornerRadius = LookViews.dimension(context, R.attr.cardRounding, 0f)
		}
	}
}
