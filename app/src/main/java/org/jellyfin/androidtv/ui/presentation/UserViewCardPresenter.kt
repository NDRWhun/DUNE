package org.jellyfin.androidtv.ui.presentation

import android.util.TypedValue
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.leanback.widget.Presenter
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.card.LegacyImageCardView
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItem
import org.jellyfin.androidtv.util.ImageHelper
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.sdk.model.api.ImageType
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.jellyfin.androidtv.preference.UserPreferences
import kotlin.math.roundToInt

import org.jellyfin.androidtv.util.ImagePreloader

class UserViewCardPresenter(
	val small: Boolean,
) : Presenter(), KoinComponent {
	private val imageHelper by inject<ImageHelper>()


	inner class ViewHolder(
		private val cardView: LegacyImageCardView
	) : Presenter.ViewHolder(cardView) {
		fun setItem(rowItem: BaseRowItem?) {
			val baseItem = rowItem?.baseItem

			// Set size
			val cardWidth = if (small) 133 else 224
			val cardHeight = if (small) 75 else 126
			cardView.setMainImageDimensions(cardWidth, cardHeight)

			// Load image at the size it is shown at in pixels, scaled by the image quality setting. The row zooms the
			// focused card by card_scale_focus (CardPresenter turns that zoom off, this presenter doesn't), so use the
			// zoomed size to keep the focused card sharp.
			val focusScale = cardView.resources.getFraction(R.fraction.card_scale_focus, 1, 1)
			val imageParams = cardView.mainImageView.layoutParams
			val imageWidth = imageHelper.getCardImageSize((imageParams.width * focusScale).roundToInt())
			val imageHeight = imageHelper.getCardImageSize((imageParams.height * focusScale).roundToInt())
			val image = baseItem?.itemImages[ImageType.PRIMARY]
			cardView.mainImageView.load(
				url = image?.let { imageHelper.getImageUrl(it, imageWidth, imageHeight) },
				blurHash = image?.blurHash,
				placeholder = ContextCompat.getDrawable(cardView.context, R.drawable.tile_land_folder),
				aspectRatio = ImageHelper.ASPECT_RATIO_16_9,
				blurHashResolution = 32,
				imageWidth = imageWidth,
				imageHeight = imageHeight,
			)

			// Set title
			cardView.setTitleText(rowItem?.getName(cardView.context))
		}
	}

	override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
		val cardView = LegacyImageCardView(parent.context, true)
		cardView.isFocusable = true
		cardView.isFocusableInTouchMode = true

		val typedValue = TypedValue()
		val theme = parent.context.theme
		theme.resolveAttribute(R.attr.cardViewBackground, typedValue, true)
		@ColorInt val color = typedValue.data
		cardView.setBackgroundColor(color)

		return ViewHolder(cardView)
	}

    // This version is called by the framework with payloads
    override fun onBindViewHolder(
        viewHolder: Presenter.ViewHolder,
        item: Any,
        payloads: MutableList<Any>
    ) {
        onBindViewHolder(viewHolder, item)
    }

    // Main implementation that handles binding
    override fun onBindViewHolder(viewHolder: Presenter.ViewHolder, item: Any?) {
        if (viewHolder !is ViewHolder) return
        if (item !is BaseRowItem) {
            viewHolder.setItem(null)
            return
        }

        viewHolder.setItem(item)
    }

    @Suppress("UNUSED_PARAMETER")
    override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder) {
        if (viewHolder is ViewHolder) viewHolder.setItem(null)
    }
}
