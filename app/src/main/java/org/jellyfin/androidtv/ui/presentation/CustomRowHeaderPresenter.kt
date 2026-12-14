package org.jellyfin.androidtv.ui.presentation

import android.view.ViewGroup
import android.widget.TextView
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.RowHeaderPresenter
import org.jellyfin.androidtv.ui.base.LookViews

class CustomRowHeaderPresenter : RowHeaderPresenter() {
    override fun onCreateViewHolder(parent: ViewGroup): Presenter.ViewHolder =
        super.onCreateViewHolder(parent).also { applyLookFont(it) }

    @Suppress("UNUSED_PARAMETER")
    override fun onSelectLevelChanged(holder: ViewHolder) {
        // No action needed
    }

    companion object {
        /**
         * Sets the title font of the look on the title of a row header (none in the legacy Classic look). Its
         * colour and size come from the look's rowHeaderStyle.
         */
        @JvmStatic
        fun applyLookFont(holder: Presenter.ViewHolder) {
            val title = holder.view.findViewById<TextView>(androidx.leanback.R.id.row_header) ?: return
            LookViews.applyTitleFont(title)
        }
    }
}
