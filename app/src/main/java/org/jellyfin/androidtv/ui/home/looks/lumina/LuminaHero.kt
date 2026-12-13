package org.jellyfin.androidtv.ui.home.looks.lumina

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Carousel
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.Text
import androidx.tv.material3.rememberCarouselState
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.home.looks.preview.LookPreview
import org.jellyfin.androidtv.ui.home.looks.shared.HomeLookActions
import org.jellyfin.androidtv.ui.home.looks.shared.LOOK_META_SEPARATOR
import org.jellyfin.androidtv.ui.home.looks.shared.LogoOrTitle
import org.jellyfin.androidtv.ui.home.looks.shared.LookImage
import org.jellyfin.androidtv.ui.home.looks.shared.LookItem
import org.jellyfin.androidtv.ui.home.looks.shared.PreloadLookImages
import org.jellyfin.androidtv.ui.home.looks.shared.alphaMask
import org.jellyfin.androidtv.ui.home.looks.shared.awaitRequestFocus
import org.jellyfin.androidtv.ui.home.looks.shared.runtimeOrSeasons
import org.jellyfin.androidtv.util.locale
import java.time.LocalDateTime
import java.time.format.TextStyle as DateTextStyle

/**
 * The hero moves on to the next item after this long, unless it has focus.
 */
private const val HERO_ADVANCE_MILLIS = 8_000L
private const val HERO_CROSSFADE_MILLIS = 600

/**
 * Backdrops loaded ahead of the one shown.
 */
private const val HERO_PRELOAD = 2
private const val META_GENRES = 2

private val HeroCrossfade: ContentTransform =
	fadeIn(tween(HERO_CROSSFADE_MILLIS)) togetherWith fadeOut(tween(HERO_CROSSFADE_MILLIS))

private val LookItem.heroImage
	get() = images.backdrop ?: images.landscape

/**
 * The full-screen hero: a backdrop with the logo, status, meta line, overview and buttons of an item, moving on
 * to the next item every 8 seconds while it doesn't have focus. Right from the last button shows the next item, and
 * Left and Right on the dots below the buttons change the item while focus stays on the dots.
 *
 * @param label the library name shown above the title, if any
 * @param autoAdvance false while the hero is scrolled away
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun LuminaHero(
	items: List<LookItem>,
	label: (LookItem) -> String?,
	autoAdvance: Boolean,
	focus: LuminaFocus,
	actions: HomeLookActions,
	now: LocalDateTime,
	modifier: Modifier = Modifier,
) {
	val carouselState = rememberCarouselState()
	SideEffect { focus.heroHasDots = items.size > 1 }
	// After the remote changes the slide, the carousel itself has focus, which doesn't show
	var carouselFocused by remember { mutableStateOf(false) }
	// Focus is on the carousel or one of its buttons
	var heroFocused by remember { mutableStateOf(false) }

	if (autoAdvance) {
		val upcoming = remember(items, carouselState.activeItemIndex) {
			luminaUpcoming(items, carouselState.activeItemIndex, HERO_PRELOAD).mapNotNull { it.heroImage }
		}
		PreloadLookImages(upcoming, LuminaSizes.HeroImage)
	}

	Carousel(
		itemCount = items.size,
		carouselState = carouselState,
		autoScrollDurationMillis = if (autoAdvance) HERO_ADVANCE_MILLIS else Long.MAX_VALUE,
		contentTransformStartToEnd = HeroCrossfade,
		contentTransformEndToStart = HeroCrossfade,
		carouselIndicator = {
			LuminaDots(
				count = items.size,
				active = carouselState.activeItemIndex,
				focus = focus,
				modifier = Modifier
					.align(Alignment.TopCenter)
					// An offset, not padding: padding would leave the dots only the few dp below them in the hero
					.offset(y = LuminaSizes.DotsCenter - LuminaSizes.Dot / 2),
			)
		},
		modifier = modifier.onFocusChanged {
			carouselFocused = it.isFocused
			heroFocused = it.hasFocus
			if (it.hasFocus) focus.area = LuminaArea.HERO
		},
	) { index ->
		val item = items.getOrNull(index)
		if (item != null) {
			LuminaSlide(
				item = item,
				label = label(item),
				active = index == carouselState.activeItemIndex,
				carouselFocused = carouselFocused,
				preview = index == carouselState.activeItemIndex && heroFocused,
				focus = focus,
				actions = actions,
				now = now,
			)
		}
	}
}

/**
 * A hero slide. While [preview], the video preview of the item plays over the backdrop, under its scrim.
 */
@Composable
private fun LuminaSlide(
	item: LookItem,
	label: String?,
	active: Boolean,
	carouselFocused: Boolean,
	preview: Boolean,
	focus: LuminaFocus,
	actions: HomeLookActions,
	now: LocalDateTime,
) {
	LaunchedEffect(active, carouselFocused) {
		// Hand the focus of the carousel to PLAY of the new slide, or back to the dots when they changed it
		if (active && carouselFocused) {
			if (focus.heroOnDots) focus.heroDots.awaitRequestFocus() else focus.heroButton.awaitRequestFocus()
		}
	}

	Box(modifier = Modifier.fillMaxSize()) {
		// The backdrop, darker at the left for the texts, fades out at the bottom into the background of the page
		Box(
			modifier = Modifier
				.fillMaxSize()
				.alphaMask(LuminaBrushes.HeroBottom),
		) {
			LookImage(
				image = item.heroImage,
				size = LuminaSizes.HeroImage,
				modifier = Modifier.fillMaxSize(),
				contentScale = ContentScale.Crop,
				alignment = Alignment.TopCenter,
			)
			LookPreview(item = item, active = preview, modifier = Modifier.fillMaxSize())
			Box(
				modifier = Modifier
					.fillMaxSize()
					.background(LuminaBrushes.HeroLeft),
			)
		}

		LuminaHeroText(
			item = item,
			label = label,
			active = active,
			focus = focus,
			actions = actions,
			now = now,
			modifier = Modifier
				.align(Alignment.BottomStart)
				.padding(start = LuminaSizes.ContentStart, bottom = LuminaSizes.HeroHeight - LuminaSizes.HeroButtonsBottom),
		)
	}
}

/**
 * The texts and buttons of a slide. They grow upwards from the buttons; the logo takes the room that is left,
 * up to its full size.
 */
@Composable
private fun LuminaHeroText(
	item: LookItem,
	label: String?,
	active: Boolean,
	focus: LuminaFocus,
	actions: HomeLookActions,
	now: LocalDateTime,
	modifier: Modifier = Modifier,
) {
	val status = luminaStatusText(item, now)
	val rating = item.officialRating?.takeIf { it.isNotBlank() }
	val meta = listOfNotNull(
		item.year?.toString(),
		item.runtimeOrSeasons(),
		item.genres.take(META_GENRES).joinToString(", ").takeIf { it.isNotBlank() },
	).joinToString(LOOK_META_SEPARATOR)
	val overview = item.overview?.takeIf { it.isNotBlank() }

	Column(
		verticalArrangement = Arrangement.Bottom,
		modifier = modifier
			.width(LuminaSizes.HeroTextWidth)
			.heightIn(max = LuminaSizes.HeroButtonsBottom - LuminaSizes.HeroTextTop),
	) {
		if (label != null) {
			Text(text = label, style = LuminaText.Label, maxLines = 1, overflow = TextOverflow.Ellipsis)
			Spacer(modifier = Modifier.height(6.dp))
		}

		// The logo gets the room the other texts leave, up to its full size, and is requested at that size
		BoxWithConstraints(modifier = Modifier.weight(1f, fill = false)) {
			LogoOrTitle(
				item = item,
				size = DpSize(LuminaSizes.Logo.width, minOf(maxHeight, LuminaSizes.Logo.height)),
				titleStyle = LuminaText.HeroTitle,
			)
		}
		Spacer(modifier = Modifier.height(12.dp))

		if (status != null) {
			Text(text = status, style = LuminaText.Status, maxLines = 1, overflow = TextOverflow.Ellipsis)
			Spacer(modifier = Modifier.height(6.dp))
		}

		if (rating != null || meta.isNotEmpty()) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				if (rating != null) {
					Text(
						text = rating,
						style = LuminaText.Chip,
						maxLines = 1,
						modifier = Modifier
							.border(1.dp, LuminaColors.TextSecondary, LuminaShapes.Chip)
							.padding(horizontal = 4.dp),
					)
					if (meta.isNotEmpty()) Spacer(modifier = Modifier.width(8.dp))
				}
				if (meta.isNotEmpty()) {
					Text(text = meta, style = LuminaText.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
				}
			}
			Spacer(modifier = Modifier.height(10.dp))
		}

		if (overview != null) {
			Text(text = overview, style = LuminaText.Overview, maxLines = 2, overflow = TextOverflow.Ellipsis)
			Spacer(modifier = Modifier.height(16.dp))
		}

		LuminaHeroButtons(item = item, active = active, focus = focus, actions = actions)
	}
}

@Composable
private fun luminaStatusText(item: LookItem, now: LocalDateTime): String? {
	val status = remember(item, now) { luminaHeroStatus(item, now) } ?: return null
	return when (status) {
		is LuminaStatus.NewEpisodeEvery -> {
			val locale = LocalContext.current.locale
			val days = status.days.map { it.getDisplayName(DateTextStyle.FULL, locale) }
			val daysText = if (days.size == 1) days.first()
			else stringResource(R.string.lumina_days_and, days.dropLast(1).joinToString(", "), days.last())
			stringResource(R.string.lumina_new_episode_every, daysText)
		}

		LuminaStatus.NewEpisodes -> stringResource(R.string.lumina_new_episodes)
		LuminaStatus.NewMovie -> stringResource(R.string.lumina_new_movie)
	}
}

/**
 * PLAY and the watchlist button. A long press on PLAY opens the details instead.
 */
@Composable
private fun LuminaHeroButtons(
	item: LookItem,
	active: Boolean,
	focus: LuminaFocus,
	actions: HomeLookActions,
) {
	val locale = LocalContext.current.locale
	// Up goes to the tabs, Down to the dots in the middle, not to the row tile below the buttons. Set here, not left
	// to the search of the focus, which the dots in the middle can confuse
	val toDots = Modifier.focusProperties {
		up = focus.selectedTab
		if (focus.heroHasDots) down = focus.heroDots
	}

	Row(
		horizontalArrangement = Arrangement.spacedBy(12.dp),
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier.onFocusChanged { if (it.hasFocus) focus.heroOnDots = false },
	) {
		Button(
			onClick = { actions.playItem(item) },
			onLongClick = { actions.openItem(item) },
			// Only the slide that is shown takes focus, not the one fading out
			modifier = Modifier
				.height(LuminaSizes.Button)
				.then(toDots)
				.then(if (active) Modifier.focusRequester(focus.heroButton) else Modifier),
			scale = ButtonDefaults.scale(focusedScale = 1f),
			shape = ButtonDefaults.shape(shape = LuminaShapes.Button),
			colors = ButtonDefaults.colors(
				containerColor = LuminaColors.Button,
				contentColor = LuminaColors.TextPrimary,
				focusedContainerColor = LuminaColors.TextPrimary,
				focusedContentColor = LuminaColors.Background,
				pressedContainerColor = LuminaColors.TextPrimary,
				pressedContentColor = LuminaColors.Background,
			),
			contentPadding = PaddingValues(start = 14.dp, end = 18.dp),
		) {
			Icon(
				painter = painterResource(R.drawable.lumina_ic_play),
				contentDescription = null,
				modifier = Modifier.size(18.dp),
			)
			Spacer(modifier = Modifier.width(8.dp))
			Text(text = stringResource(R.string.lbl_play).uppercase(locale), style = LuminaText.Button)
		}

		IconButton(
			onClick = { actions.setFavorite(item, !item.favorite) },
			// Right from the last button shows the next slide
			modifier = Modifier
				.then(toDots)
				.focusProperties { right = FocusRequester.Cancel },
			scale = IconButtonDefaults.scale(focusedScale = 1f),
			colors = IconButtonDefaults.colors(
				containerColor = LuminaColors.Button,
				contentColor = LuminaColors.TextPrimary,
				focusedContainerColor = LuminaColors.TextPrimary,
				focusedContentColor = LuminaColors.Background,
				pressedContainerColor = LuminaColors.TextPrimary,
				pressedContentColor = LuminaColors.Background,
			),
		) {
			Icon(
				painter = painterResource(if (item.favorite) R.drawable.lumina_ic_check else R.drawable.lumina_ic_add),
				contentDescription = stringResource(
					if (item.favorite) R.string.lumina_watchlist_remove else R.string.lumina_watchlist_add,
				),
				modifier = Modifier.size(20.dp),
			)
		}
	}
}

/**
 * One dot per slide, the one shown in white. Down from the buttons focuses them: Left and Right then go to the
 * previous and next slide (the carousel changes it), Up goes back to PLAY.
 */
@Composable
private fun LuminaDots(
	count: Int,
	active: Int,
	focus: LuminaFocus,
	modifier: Modifier = Modifier,
) {
	if (count < 2) return

	var focused by remember { mutableStateOf(false) }
	val dot = if (focused) LuminaSizes.Dot + 2.dp else LuminaSizes.Dot
	val description = stringResource(R.string.lumina_hero_slide, active + 1, count)

	Row(
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			// Centred on the same line as the dots without focus. An offset, as it can be negative, unlike padding
			.offset(y = (LuminaSizes.Dot - dot) / 2 - DotsPadding)
			.background(if (focused) LuminaColors.Button else Color.Transparent, CircleShape)
			.border(2.dp, if (focused) LuminaColors.TextPrimary else Color.Transparent, CircleShape)
			.padding(horizontal = DotsPadding + 4.dp, vertical = DotsPadding)
			.focusRequester(focus.heroDots)
			.focusProperties {
				up = focus.heroButton
				// Left and Right stay here, so the carousel takes them as a change of slide
				left = FocusRequester.Cancel
				right = FocusRequester.Cancel
			}
			// Down goes into the first row, to the tile that had focus last there. The search of the focus doesn't
			// find the rows from the dots in the middle of the hero, and ends up back on PLAY
			.onPreviewKeyEvent { event ->
				event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown && focus.enterFirstRow()
			}
			.onFocusChanged {
				focused = it.isFocused
				if (it.isFocused) focus.heroOnDots = true
			}
			.semantics { contentDescription = description }
			.focusable(),
	) {
		repeat(count) { index ->
			Box(
				modifier = Modifier
					.size(dot)
					.background(if (index == active) LuminaColors.TextPrimary else LuminaColors.InactiveDot, CircleShape),
			)
		}
	}
}

private val DotsPadding = 6.dp
