package org.jellyfin.androidtv.ui.home.looks.nocturne

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Carousel
import androidx.tv.material3.CarouselDefaults
import androidx.tv.material3.CarouselState
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import androidx.tv.material3.rememberCarouselState
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreview
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.LOOK_META_SEPARATOR
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.PreloadLookImages
import org.jellyfin.androidtv.ui.home.looks.shared.alphaMask
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
import org.jellyfin.androidtv.ui.home.looks.shared.runtimeOrSeasons
import org.jellyfin.androidtv.ui.home.looks.shared.tryRequestFocus
import org.jellyfin.androidtv.util.locale

/**
 * How long a hero slide shows before the next one, while the hero shows and doesn't have focus.
 */
private const val SLIDE_MILLIS = 8_000L

/**
 * The cross-fade between two hero slides.
 */
private const val SLIDE_FADE_MILLIS = 400

/**
 * Slides after the current one whose backdrop and logo load in the background, so with the current one at most
 * 3 backdrops load at a time.
 */
private const val PRELOAD_SLIDES = 2

private val ButtonShape = RoundedCornerShape(3.dp)

// A strong scrim from the left for the texts
private val LeftScrim = Brush.horizontalGradient(
	0f to NocturneColors.Background,
	0.15f to NocturneColors.Background.copy(alpha = 0.9f),
	0.35f to NocturneColors.Background.copy(alpha = 0.55f),
	0.6f to Color.Transparent,
)

// The bottom fades out into the background picture of the page. A mask: only its alpha counts.
private val BottomFade = Brush.verticalGradient(
	0.5f to Color.Black,
	0.82f to Color.Black.copy(alpha = 0.25f),
	1f to Color.Transparent,
)

// A light scrim at the top, for the clock
private val TopScrim = Brush.verticalGradient(
	0f to NocturneColors.Background.copy(alpha = 0.5f),
	0.22f to Color.Transparent,
)

/**
 * The full-screen hero of the Nocturne look: the featured items as slides, one at a time, with a button and
 * dashes for the slides. Left and Right go to the previous and next slide; Left on the first slide goes on to
 * the menu. While [autoAdvance] is true and the hero doesn't have focus, the slides move on by themselves.
 *
 * Focus that enters the hero lands on the button of the current slide.
 *
 * @param entry put on the hero, to move focus to it.
 * @param autoAdvance false while the hero is (mostly) out of view, so it doesn't change slides and load
 * backdrops that nobody sees.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun NocturneHero(
	items: List<LookItem>,
	entry: FocusRequester,
	autoAdvance: Boolean,
	actions: HomeLookActions,
	modifier: Modifier = Modifier,
) {
	if (items.isEmpty()) return

	val carouselState = rememberCarouselState()
	val buttons = remember(items.size) { List(items.size) { FocusRequester() } }
	val carouselBox = remember { FocusRequester() }
	var carouselBoxFocused by remember { mutableStateOf(false) }
	var heroFocused by remember { mutableStateOf(false) }
	val active = carouselState.activeItemIndex.coerceIn(items.indices)
	val backdropSize = DpSize(LocalConfiguration.current.screenWidthDp.dp, NocturneSizes.BackdropHeight)

	// The carousel focuses its own box to change slides, and a reload with fewer slides can take away the slide
	// with focus: then focus goes on to the button of the slide that shows
	LaunchedEffect(carouselBoxFocused, active) {
		if (carouselBoxFocused || heroFocused) {
			withFrameNanos { }
			buttons[active].awaitRequestFocus()
		}
	}

	// Load the next slides ahead, so they show right away
	val upcoming = remember(items, active) {
		(1..PRELOAD_SLIDES).map { items[(active + it) % items.size] }.distinct() - items[active]
	}
	PreloadLookImages(upcoming.mapNotNull { it.images.backdrop }, backdropSize)
	PreloadLookImages(upcoming.mapNotNull { it.images.logo }, NocturneSizes.HeroTitle, cover = false)

	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(NocturneSizes.HeroHeight)
			.onFocusChanged { heroFocused = it.hasFocus }
			.focusRequester(entry)
			.focusProperties {
				onEnter = { buttons[carouselState.activeItemIndex.coerceIn(buttons.indices)].tryRequestFocus() }
			}
			.focusGroup()
			.onPreviewKeyEvent { event -> onSlideKey(event, carouselState, items.size, carouselBox) },
	) {
		Carousel(
			itemCount = items.size,
			carouselState = carouselState,
			// The carousel doesn't move on by itself with the longest duration
			autoScrollDurationMillis = if (autoAdvance) SLIDE_MILLIS else Long.MAX_VALUE,
			contentTransformStartToEnd = fadeIn(tween(SLIDE_FADE_MILLIS)) togetherWith fadeOut(tween(SLIDE_FADE_MILLIS)),
			contentTransformEndToStart = fadeIn(tween(SLIDE_FADE_MILLIS)) togetherWith fadeOut(tween(SLIDE_FADE_MILLIS)),
			carouselIndicator = {
				if (items.size > 1) {
					CarouselDefaults.IndicatorRow(
						itemCount = items.size,
						activeItemIndex = carouselState.activeItemIndex,
						spacing = 5.dp,
						modifier = Modifier
							.align(Alignment.TopCenter)
							.padding(top = NocturneSizes.IndicatorTop),
					) { isActive ->
						Box(
							modifier = Modifier
								.size(width = 16.dp, height = 3.dp)
								.background(if (isActive) Color.White else NocturneColors.Inactive),
						)
					}
				}
			},
			modifier = Modifier
				.fillMaxSize()
				.focusRequester(carouselBox)
				.onFocusChanged { carouselBoxFocused = it.isFocused },
		) { index ->
			val item = items.getOrNull(index)
			if (item != null) {
				NocturneSlide(
					item = item,
					button = buttons[index],
					backdropSize = backdropSize,
					preview = index == active && heroFocused,
					actions = actions,
				)
			}
		}
	}
}

/**
 * Turns Left and Right into slide changes. The carousel only changes slides itself while its own box has
 * focus; with focus on the button, Right would move focus to the rows. Returns true when the key is used up.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
private fun onSlideKey(
	event: KeyEvent,
	carouselState: CarouselState,
	itemCount: Int,
	carouselBox: FocusRequester,
): Boolean {
	if (event.type != KeyEventType.KeyDown) return false
	val forward = when (event.key) {
		Key.DirectionRight -> true
		Key.DirectionLeft -> false
		else -> return false
	}
	val index = carouselState.activeItemIndex

	return when {
		// Holding a direction doesn't race through the slides
		event.nativeKeyEvent.repeatCount > 0 -> true
		// Left on the first slide goes on to the menu
		!forward && index <= 0 -> false
		// Right on the last slide stays there
		forward && index >= itemCount - 1 -> true
		// The carousel changes the slide when the key gets to it
		else -> {
			carouselBox.tryRequestFocus()
			false
		}
	}
}

/**
 * A hero slide: the backdrop under its scrims, and the texts and button of the item. While [preview], the video
 * preview of the item plays over the backdrop, under the scrims.
 */
@Composable
private fun NocturneSlide(
	item: LookItem,
	button: FocusRequester,
	backdropSize: DpSize,
	preview: Boolean,
	actions: HomeLookActions,
) {
	Box(modifier = Modifier.fillMaxSize()) {
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(backdropSize.height)
				.alphaMask(BottomFade)
				.drawWithContent {
					drawContent()
					drawRect(LeftScrim)
					drawRect(TopScrim)
				},
		) {
			LookImage(
				image = item.images.backdrop,
				size = backdropSize,
				modifier = Modifier.fillMaxSize(),
				alignment = Alignment.TopCenter,
			)
			LookPreview(item = item, active = preview, modifier = Modifier.fillMaxSize())
		}

		NocturneHeroText(
			item = item,
			button = button,
			actions = actions,
			modifier = Modifier
				.padding(start = NocturneSizes.ContentStart, top = NocturneSizes.HeroTextTop)
				.width(NocturneSizes.HeroTextWidth),
		)
	}
}

@Composable
private fun NocturneHeroText(
	item: LookItem,
	button: FocusRequester,
	actions: HomeLookActions,
	modifier: Modifier = Modifier,
) {
	val locale = LocalContext.current.locale

	Column(modifier = modifier) {
		val label = when (item.nocturneHeroLabel) {
			NocturneHeroLabel.ORIGINAL_SERIES -> stringResource(R.string.nocturne_original_series)
			NocturneHeroLabel.SERIES -> stringResource(R.string.lbl_series)
			NocturneHeroLabel.MOVIE -> stringResource(R.string.nocturne_movie)
			null -> null
		}
		if (label != null) {
			Text(
				text = label.uppercase(locale),
				style = NocturneText.Label,
				maxLines = 1,
			)
			Spacer(modifier = Modifier.height(10.dp))
		}

		NocturneTitle(item)
		Spacer(modifier = Modifier.height(16.dp))
		NocturneMeta(item)

		val overview = item.overview?.takeIf { it.isNotBlank() }
		if (overview != null) {
			Spacer(modifier = Modifier.height(14.dp))
			Text(
				text = overview,
				style = NocturneText.Synopsis,
				maxLines = 3,
				overflow = TextOverflow.Ellipsis,
			)
		}

		Spacer(modifier = Modifier.height(26.dp))
		val action = item.nocturneHeroAction
		NocturneButton(
			text = when (action) {
				NocturneHeroAction.GO_TO_SERIES -> stringResource(R.string.nocturne_go_to_series)
				NocturneHeroAction.PLAY -> stringResource(R.string.lbl_play)
				NocturneHeroAction.OPEN -> stringResource(R.string.lbl_open)
			},
			onClick = {
				if (action == NocturneHeroAction.PLAY) actions.playItem(item) else actions.openItem(item)
			},
			modifier = Modifier.focusRequester(button),
		)
	}
}

/**
 * The title logo, or the title in capitals when there is no logo or it can't be loaded.
 */
@Composable
private fun NocturneTitle(item: LookItem) {
	val logo = item.images.logo
	var logoFailed by remember(logo) { mutableStateOf(false) }

	if (logo != null && !logoFailed) {
		LookImage(
			image = logo,
			size = NocturneSizes.HeroTitle,
			modifier = Modifier.size(NocturneSizes.HeroTitle),
			contentDescription = item.title,
			contentScale = ContentScale.Fit,
			alignment = Alignment.BottomStart,
			onError = { logoFailed = true },
		)
	} else {
		Text(
			text = item.title.uppercase(LocalContext.current.locale),
			style = NocturneText.Title,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
		)
	}
}

/**
 * The meta line: a square rating chip, then year, genre and the runtime or seasons.
 */
@Composable
private fun NocturneMeta(item: LookItem) {
	val rating = item.officialRating?.takeIf { it.isNotBlank() }
	val parts = listOfNotNull(item.year?.toString(), item.genres.firstOrNull(), item.runtimeOrSeasons())
	if (rating == null && parts.isEmpty()) return

	Row(verticalAlignment = Alignment.CenterVertically) {
		if (rating != null) {
			Text(
				text = rating,
				style = NocturneText.Rating,
				maxLines = 1,
				modifier = Modifier
					.border(1.dp, NocturneColors.ChipBorder)
					.padding(horizontal = 4.dp, vertical = 1.dp),
			)
			if (parts.isNotEmpty()) Spacer(modifier = Modifier.width(8.dp))
		}
		if (parts.isNotEmpty()) {
			Text(
				text = parts.joinToString(LOOK_META_SEPARATOR),
				style = NocturneText.Meta,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
		}
	}
}

/**
 * The button of the Nocturne look: dark, with a purple outline when it has focus.
 */
@Composable
internal fun NocturneButton(
	text: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Button(
		onClick = onClick,
		modifier = modifier.height(NocturneSizes.ButtonHeight),
		scale = ButtonDefaults.scale(focusedScale = 1f),
		shape = ButtonDefaults.shape(ButtonShape),
		colors = ButtonDefaults.colors(
			containerColor = NocturneColors.Button,
			contentColor = Color.White,
			focusedContainerColor = NocturneColors.Button,
			focusedContentColor = Color.White,
		),
		border = ButtonDefaults.border(
			focusedBorder = Border(border = BorderStroke(2.dp, NocturneColors.Accent), shape = ButtonShape),
		),
		contentPadding = PaddingValues(horizontal = 20.dp),
	) {
		Text(text = text, style = NocturneText.Button, maxLines = 1)
	}
}
