package org.jellyfin.androidtv.ui.base

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.SparseArray
import android.util.TypedValue
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.core.content.res.ResourcesCompat
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.HomeStyle
import timber.log.Timber
import java.lang.ref.WeakReference

/**
 * The look of the old (XML) screens, read from the theme attributes of the activity (attrs.xml): the looks set
 * them in theme_ember.xml, theme_lumina.xml and theme_nocturne.xml, the legacy Classic look keeps the values of
 * Theme.Jellyfin.
 */
object LookViews {
	/**
	 * The fonts that finished loading, by font resource: a view created later gets its font right away instead of
	 * showing the system font for a moment.
	 */
	private val loaded = SparseArray<Typeface>()
	private val handler by lazy { Handler(Looper.getMainLooper()) }

	/**
	 * Whether the theme of [context] is the theme of a look, not the legacy Classic look: the cards of a look
	 * ([R.attr.cardTitleMode] other than classic) follow the look's attributes.
	 */
	@JvmStatic
	fun isLook(context: Context): Boolean = cardTitleMode(context) != CARD_TITLE_CLASSIC

	/**
	 * The look of the theme of [context] ([R.attr.lookStyle]), for the Compose parts of the old screens: they follow
	 * the theme of their screen, like the views around them. [HomeStyle.CLASSIC] for the legacy themes.
	 */
	@JvmStatic
	fun look(context: Context): HomeStyle = when (resolve(context, R.attr.lookStyle)?.data) {
		LOOK_EMBER -> HomeStyle.EMBER
		LOOK_LUMINA -> HomeStyle.LUMINA
		LOOK_NOCTURNE -> HomeStyle.NOCTURNE
		else -> HomeStyle.CLASSIC
	}

	/**
	 * How the cards show their title: [CARD_TITLE_CLASSIC], [CARD_TITLE_ALWAYS] or [CARD_TITLE_FOCUSED].
	 */
	@JvmStatic
	fun cardTitleMode(context: Context): Int = resolve(context, R.attr.cardTitleMode)
		?.takeIf { it.type in TypedValue.TYPE_FIRST_INT..TypedValue.TYPE_LAST_INT }
		?.data
		?: CARD_TITLE_CLASSIC

	@JvmStatic
	@ColorInt
	fun color(context: Context, @AttrRes attr: Int, @ColorInt fallback: Int): Int {
		val value = resolve(context, attr) ?: return fallback
		return when {
			value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT -> value.data
			value.resourceId != 0 -> context.getColor(value.resourceId)
			else -> fallback
		}
	}

	@JvmStatic
	fun dimension(context: Context, @AttrRes attr: Int, fallback: Float): Float {
		val value = resolve(context, attr) ?: return fallback
		return if (value.type == TypedValue.TYPE_DIMENSION) value.getDimension(context.resources.displayMetrics) else fallback
	}

	@JvmStatic
	fun getFloat(context: Context, @AttrRes attr: Int, fallback: Float): Float {
		val value = resolve(context, attr) ?: return fallback
		return if (value.type == TypedValue.TYPE_FLOAT) value.float else fallback
	}

	/**
	 * The value of an enum or integer attribute, like [R.attr.actionButtonLabels].
	 */
	@JvmStatic
	fun enumValue(context: Context, @AttrRes attr: Int, fallback: Int): Int = resolve(context, attr)
		?.takeIf { it.type in TypedValue.TYPE_FIRST_INT..TypedValue.TYPE_LAST_INT }
		?.data
		?: fallback

	@JvmStatic
	fun getBoolean(context: Context, @AttrRes attr: Int, fallback: Boolean): Boolean {
		val value = resolve(context, attr) ?: return fallback
		return if (value.type == TypedValue.TYPE_INT_BOOLEAN) value.data != 0 else fallback
	}

	/**
	 * Sets the title font of the look ([R.attr.lookTitleFont]) on [view]. Nothing changes in the legacy Classic
	 * look, which has no font of its own.
	 */
	@JvmStatic
	fun applyTitleFont(view: TextView) = applyFont(view, R.attr.lookTitleFont)

	/**
	 * Sets the body font of the look ([R.attr.lookBodyFont]) on [view], see [applyTitleFont].
	 */
	@JvmStatic
	fun applyBodyFont(view: TextView) = applyFont(view, R.attr.lookBodyFont)

	/**
	 * Sets the font of the theme attribute [attr] on [view]. The look fonts are downloadable fonts: the view keeps
	 * its font until the look font is loaded, and keeps it for good when it can't be loaded (no Google Play
	 * services, no network, tests).
	 */
	@JvmStatic
	fun applyFont(view: TextView, @AttrRes attr: Int) {
		val font = resolve(view.context, attr)?.resourceId ?: 0
		if (font == 0) return

		loaded[font]?.let {
			view.typeface = it
			return
		}

		// Until the font is there, the system sans-serif in the same weight, like the Compose screens of the look
		val name = view.resources.getResourceEntryName(font)
		view.typeface = when {
			name.endsWith("_bold") -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
			name.endsWith("_medium") -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
			// The narrow title font of Nocturne
			name.startsWith("oswald") -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
			else -> Typeface.SANS_SERIF
		}

		val target = WeakReference(view)
		try {
			ResourcesCompat.getFont(view.context, font, object : ResourcesCompat.FontCallback() {
				override fun onFontRetrieved(typeface: Typeface) {
					loaded.put(font, typeface)
					target.get()?.typeface = typeface
				}

				override fun onFontRetrievalFailed(reason: Int) {
					Timber.d("Look font not available (%d)", reason)
				}
			}, handler)
		} catch (@Suppress("TooGenericExceptionCaught") err: Exception) {
			Timber.w(err, "Could not load look font")
		}
	}

	private fun resolve(context: Context, @AttrRes attr: Int): TypedValue? {
		val value = TypedValue()
		return if (context.theme.resolveAttribute(attr, value, true) && value.type != TypedValue.TYPE_NULL) value else null
	}

	private const val LOOK_EMBER = 1
	private const val LOOK_LUMINA = 2
	private const val LOOK_NOCTURNE = 3

	const val CARD_TITLE_CLASSIC = 0
	const val CARD_TITLE_ALWAYS = 1
	const val CARD_TITLE_FOCUSED = 2
}
