package org.jellyfin.androidtv.ui.home.looks.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.tv.material3.Text

/**
 * The title logo of an item, fitted into [size], or its title as text when it has no logo or the logo can't
 * be loaded. Both take the same space, so the layout doesn't move when a logo fails.
 *
 * @param titleStyle the style of the title text. Give it a color: there is no theme around the looks, so the
 * text would otherwise be black.
 * @param alignment where the logo or title sits inside [size], bottom-left by default like the hero texts.
 */
@Composable
fun LogoOrTitle(
	item: LookItem,
	size: DpSize,
	titleStyle: TextStyle,
	modifier: Modifier = Modifier,
	alignment: Alignment = Alignment.BottomStart,
	titleMaxLines: Int = 2,
) {
	val logo = item.images.logo
	var logoFailed by remember(logo) { mutableStateOf(false) }

	Box(
		modifier = modifier.size(size),
		contentAlignment = alignment,
	) {
		if (logo != null && !logoFailed) {
			LookImage(
				image = logo,
				size = size,
				modifier = Modifier.fillMaxSize(),
				contentDescription = item.title,
				contentScale = ContentScale.Fit,
				alignment = alignment,
				onError = { logoFailed = true },
			)
		} else {
			Text(
				text = item.title,
				style = titleStyle,
				maxLines = titleMaxLines,
				overflow = TextOverflow.Ellipsis,
			)
		}
	}
}
