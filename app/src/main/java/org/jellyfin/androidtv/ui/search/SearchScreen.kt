package org.jellyfin.androidtv.ui.search

import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.preference.constant.HomeStyle
import org.jellyfin.androidtv.ui.base.ColorScheme
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.lookFontFamily
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItem
import org.jellyfin.androidtv.util.ImageHelper
import org.jellyfin.androidtv.util.ImagePreloader
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.koin.android.ext.android.inject
import timber.log.Timber

@Composable
fun SearchScreen(
	viewModel: SearchViewModel,
	onNavigateToItem: (BaseRowItem) -> Unit,
	onVoiceSearch: () -> Unit,
	modifier: Modifier = Modifier,
	initialQuery: String? = null
) {
	val context = LocalContext.current
	val searchResults by viewModel.searchResultsFlow.collectAsStateWithLifecycle()

	var query by remember { mutableStateOf(initialQuery ?: "") }
	var isSearchFocused by remember { mutableStateOf(false) }

	val searchFieldFocusRequester = remember { FocusRequester() }
	val launchVoiceSearch: () -> Unit = {
		onVoiceSearch()
	}

	val showKeyboard: () -> Unit = {
		val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
		imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)
	}

	val hideKeyboard: () -> Unit = {
		val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
		imm.hideSoftInputFromWindow(null, 0)
	}

	LaunchedEffect(Unit) {
		try {
			val backgroundService: BackgroundService by (context as FragmentActivity).inject()
			backgroundService.clearBackgrounds()
		} catch (e: Exception) {
			Timber.e(e, "Error clearing backdrops in SearchScreen")
		}
	}

	LaunchedEffect(initialQuery) {
		if (!initialQuery.isNullOrBlank()) {
			query = initialQuery
			viewModel.searchImmediately(initialQuery)
			delay(200)
		} else {
			delay(100)
			searchFieldFocusRequester.requestFocus()
		}
	}

	LaunchedEffect(searchResults) {
		if (searchResults.isNotEmpty()) {
			val imageHelper: ImageHelper by (context as FragmentActivity).inject()
			val width = 300
			val height = 450

			searchResults.forEach { group ->
				group.items.take(5).forEach { item ->
					val imageUrl = imageHelper.getPrimaryImageUrl(item, width, height)
					if (imageUrl != null) {
						ImagePreloader.preloadImages(context, listOf(imageUrl))
					}
				}
			}
		}
	}

	SearchLayout(
		query = query,
		results = searchResults.toList(),
		onQueryChange = { newQuery ->
			query = newQuery
			viewModel.searchDebounced(newQuery)
			if (newQuery.isEmpty()) {
				hideKeyboard()
			}
		},
		onSearch = {
			if (query.isNotBlank()) {
				viewModel.searchImmediately(query)
				hideKeyboard()
			}
		},
		onClear = {
			query = ""
			viewModel.searchDebounced("")
			searchFieldFocusRequester.requestFocus()
		},
		onSearchFocusChanged = {
			isSearchFocused = it
			if (it) {
				showKeyboard()
			}
		},
		onVoiceSearch = launchVoiceSearch,
		onItemClicked = onNavigateToItem,
		imageUrl = { item, width, height ->
			val imageHelper: ImageHelper by (context as FragmentActivity).inject()
			when (item.type) {
				BaseItemKind.BOX_SET -> imageHelper.getThumbImageUrl(item, width, height)
				else -> imageHelper.getPrimaryImageUrl(item, width, height)
			}
		},
		searchFieldFocusRequester = searchFieldFocusRequester,
		modifier = modifier,
	)
}

/**
 * The search page: the voice button, the search field, and the results or a message. [imageUrl] gives the address
 * of the picture of an item at a size in pixels.
 */
@Composable
internal fun SearchLayout(
	query: String,
	results: List<SearchResultGroup>,
	onQueryChange: (String) -> Unit,
	onSearch: () -> Unit,
	onClear: () -> Unit,
	onSearchFocusChanged: (Boolean) -> Unit,
	onVoiceSearch: () -> Unit,
	onItemClicked: (BaseRowItem) -> Unit,
	imageUrl: (BaseItemDto, Int, Int) -> String?,
	searchFieldFocusRequester: FocusRequester,
	modifier: Modifier = Modifier,
) {
	val style = rememberSearchStyle()
	var isVoiceButtonFocused by remember { mutableStateOf(false) }
	var isClearButtonFocused by remember { mutableStateOf(false) }
	val voiceButtonFocusRequester = remember { FocusRequester() }
	val clearButtonFocusRequester = remember { FocusRequester() }

	Column(
		modifier = modifier
			.fillMaxSize()
			.background(
				color = with(LocalContext.current) {
					val attrs = intArrayOf(R.attr.defaultBackground)
					val typedArray = obtainStyledAttributes(attrs)
					val colorInt = typedArray.getColor(0, Color.Black.toArgb())
					typedArray.recycle()
					Color(colorInt)
				}
			)
			.padding(vertical = 16.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {

		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 20.dp),
			horizontalArrangement = Arrangement.spacedBy(16.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			TVButton(
				onClick = onVoiceSearch,
				onFocusChanged = { isVoiceButtonFocused = it },
				focusRequester = voiceButtonFocusRequester,
				isFocused = isVoiceButtonFocused,
				style = style,
			) {
				Icon(
					painterResource(R.drawable.ic_mic_filled),
					contentDescription = stringResource(R.string.lbl_voice_search),
					tint = if (isVoiceButtonFocused) style.voiceIconFocused else style.buttonIcon,
					modifier = Modifier.size(24.dp)
				)
			}

			TVSearchFieldWithKeyboard(
				value = query,
				onValueChange = onQueryChange,
				onSearch = onSearch,
				onFocusChanged = onSearchFocusChanged,
				focusRequester = searchFieldFocusRequester,
				style = style,
				modifier = Modifier.weight(1f)
			)

			if (query.isNotEmpty()) {
				TVButton(
					onClick = onClear,
					onFocusChanged = { isClearButtonFocused = it },
					focusRequester = clearButtonFocusRequester,
					isFocused = isClearButtonFocused,
					style = style,
				) {
					Icon(
						Icons.Default.Close,
						contentDescription = stringResource(R.string.lbl_cancel),
						tint = if (isClearButtonFocused) style.buttonIconFocused else style.buttonIcon,
						modifier = Modifier.size(24.dp)
					)
				}
			}
		}

		AnimatedVisibility(
			visible = results.isNotEmpty(),
			enter = fadeIn(),
			exit = fadeOut()
		) {
			SearchResultsList(
				results = results,
				onItemClicked = onItemClicked,
				imageUrl = imageUrl,
				style = style,
				modifier = Modifier
					.fillMaxWidth()
					.weight(1f)
			)
		}

		if (results.isEmpty() && query.isNotBlank()) {
			Box(
				modifier = Modifier
					.fillMaxWidth()
					.weight(1f),
				contentAlignment = Alignment.Center
			) {
				Column(
					horizontalAlignment = Alignment.CenterHorizontally,
					verticalArrangement = Arrangement.spacedBy(8.dp)
				) {
					Icon(
						Icons.Default.Search,
						contentDescription = null,
						tint = style.textSecondary,
						modifier = Modifier.size(64.dp)
					)
					Text(
						text = stringResource(R.string.no_results_found),
						color = style.text,
						style = style.messageTitle ?: MaterialTheme.typography.headlineSmall
					)
					Text(
						text = stringResource(R.string.lbl_search_try),
						color = style.textSecondary,
						style = style.messageBody ?: MaterialTheme.typography.bodyMedium
					)
				}
			}
		}

		if (query.isEmpty()) {
			Box(
				modifier = Modifier
					.fillMaxWidth()
					.weight(1f),
				contentAlignment = Alignment.Center
			) {
				Column(
					horizontalAlignment = Alignment.CenterHorizontally,
					verticalArrangement = Arrangement.spacedBy(8.dp)
				) {
					Icon(
						Icons.Default.Search,
						contentDescription = null,
						tint = style.textSecondary,
						modifier = Modifier.size(64.dp)
					)
					Text(
						text = stringResource(R.string.start_typing),
						color = style.text,
						style = style.messageTitle ?: MaterialTheme.typography.headlineSmall
					)
					Text(
						text = stringResource(R.string.use_keyboard_or),
						color = style.textSecondary,
						style = style.messageBody ?: MaterialTheme.typography.bodyMedium
					)
				}
			}
		}
	}
}

@Composable
private fun TVSearchFieldWithKeyboard(
	value: String,
	onValueChange: (String) -> Unit,
	onSearch: () -> Unit,
	onFocusChanged: (Boolean) -> Unit,
	focusRequester: FocusRequester,
	style: SearchStyle,
	modifier: Modifier = Modifier
) {
	var isFocused by remember { mutableStateOf(false) }

	OutlinedTextField(
		value = value,
		onValueChange = onValueChange,
		modifier = modifier
			.height(56.dp)
			.focusRequester(focusRequester)
			.onFocusChanged { focusState ->
				isFocused = focusState.isFocused
				onFocusChanged(focusState.isFocused)
			},
		placeholder = {
			Text(
				stringResource(R.string.lbl_search_hint),
				color = style.fieldPlaceholder,
				style = style.fieldPlaceholderStyle ?: LocalTextStyle.current,
			)
		},
		leadingIcon = {
			Icon(
				Icons.Default.Search,
				contentDescription = stringResource(R.string.lbl_search_hint),
				tint = if (isFocused) style.fieldIconFocused else style.fieldIcon
			)
		},
		colors = OutlinedTextFieldDefaults.colors(
			focusedTextColor = style.fieldText.color,
			unfocusedTextColor = style.fieldText.color,
			cursorColor = style.fieldCursor,
			focusedBorderColor = style.fieldBorderFocused,
			unfocusedBorderColor = style.fieldBorder,
			focusedContainerColor = style.fieldContainerFocused,
			unfocusedContainerColor = style.fieldContainer
		),
		keyboardOptions = KeyboardOptions(
			imeAction = ImeAction.Search
		),
		keyboardActions = KeyboardActions(
			onSearch = { onSearch() }
		),
		singleLine = true,
		shape = style.fieldShape,
		textStyle = style.fieldText
	)
}

@Composable
private fun TVButton(
	onClick: () -> Unit,
	onFocusChanged: (Boolean) -> Unit,
	focusRequester: FocusRequester,
	isFocused: Boolean,
	style: SearchStyle,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit
) {
	Box(
		modifier = modifier
			.size(50.dp)
			.background(
				color = if (isFocused) style.buttonBackgroundFocused else style.buttonBackground,
				shape = CircleShape
			)
			.border(
				width = if (isFocused) 2.dp else 1.dp,
				color = if (isFocused) style.buttonBorderFocused else style.buttonBorder,
				shape = CircleShape
			)
			.focusRequester(focusRequester)
			.onFocusChanged { onFocusChanged(it.isFocused) }
			.focusable()
			.onKeyEvent { keyEvent ->
				if (keyEvent.type == KeyEventType.KeyDown &&
					(keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
				) {
					onClick()
					true
				} else {
					false
				}
			},
		contentAlignment = Alignment.Center
	) {
		content()
	}
}

@Composable
private fun SearchResultsList(
	results: List<SearchResultGroup>,
	onItemClicked: (BaseRowItem) -> Unit,
	imageUrl: (BaseItemDto, Int, Int) -> String?,
	style: SearchStyle,
	modifier: Modifier = Modifier
) {
	LazyColumn(
		modifier = modifier,
		verticalArrangement = Arrangement.spacedBy(style.groupSpacing)
	) {
		items(results, key = { it.labelRes }) { group ->
			SearchResultGroup(
				title = stringResource(group.labelRes),
				items = group.items.toList(),
				imageUrl = imageUrl,
				style = style,
				onItemClick = { baseItemDto ->
					val baseRowItem = BaseItemDtoBaseRowItem(baseItemDto)
					onItemClicked(baseRowItem)


				}
			)
		}
	}
}

@Composable
private fun SearchResultGroup(
	title: String,
	items: List<BaseItemDto>,
	imageUrl: (BaseItemDto, Int, Int) -> String?,
	style: SearchStyle,
	onItemClick: (BaseItemDto) -> Unit
) {
	Column(
		modifier = Modifier.fillMaxWidth(),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		Text(
			text = if (style.groupTitleUppercase) title.uppercase() else title,
			color = style.groupTitle?.color ?: style.text,
			style = style.groupTitle ?: MaterialTheme.typography.titleMedium,
			modifier = Modifier.padding(horizontal = 20.dp)
		)

		LazyRow(
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			contentPadding = PaddingValues(horizontal = 20.dp)
		) {
			items(items, key = { it.id }) { item ->
				SearchItemCard(
					item = item,
					imageUrl = imageUrl,
					style = style,
					onClick = { onItemClick(item) }
				)
			}
		}
	}
}

@Composable
private fun SearchItemCard(
	item: BaseItemDto,
	imageUrl: (BaseItemDto, Int, Int) -> String?,
	style: SearchStyle,
	onClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	var isCardFocused by remember { mutableStateOf(false) }

	val (cardWidth, cardHeight) = when (item.type) {
		BaseItemKind.EPISODE -> Pair(220, 110)
		BaseItemKind.MUSIC_VIDEO -> Pair(220, 110)
		BaseItemKind.BOX_SET -> Pair(220, 110)
		else -> Pair(120, 180)
	}

	Column(
		modifier = modifier.width(cardWidth.dp)
	) {
		Box(
			modifier = Modifier
				.height(cardHeight.dp)
				.onFocusChanged { isCardFocused = it.isFocused }
				.scale(if (isCardFocused) style.cardFocusScale else 1.0f)
				.border(
					width = style.cardBorderWidth,
					color = if (isCardFocused) style.cardBorderFocused else style.cardBorder,
					shape = style.cardBorderShape
				)
				.clip(style.cardShape)
				.then(if (style.cardPlaceholder != null) Modifier.background(style.cardPlaceholder) else Modifier)
				.clickable { onClick() }
		) {
			val placeholder = style.cardPlaceholder?.let { ColorPainter(it) }
			AsyncImage(
				model = imageUrl(item, cardWidth * 2, cardHeight * 2),
				contentDescription = item.name,
				modifier = Modifier.fillMaxSize(),
				placeholder = placeholder,
				error = placeholder,
				fallback = placeholder,
				contentScale = androidx.compose.ui.layout.ContentScale.Crop
			)
		}

		// A bar under the card with focus, in looks that have one
		style.cardFocusBar?.let { bar ->
			Spacer(modifier = Modifier.height(7.dp))
			Box(
				modifier = Modifier
					.fillMaxWidth()
					.height(2.dp)
					.graphicsLayer { alpha = if (isCardFocused) 1f else 0f }
					.background(bar),
			)
		}

		Box(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 1.dp, vertical = style.cardTextPadding)
		) {
			val displayText = when (item.type) {
				BaseItemKind.EPISODE -> {
					val seriesName = item.seriesName ?: ""
					val episodeName = item.name ?: ""
					val seasonNumber = item.parentIndexNumber ?: 0
					val episodeNumber = item.indexNumber ?: 0

					if (seriesName.isNotBlank() && episodeName.isNotBlank()) {
						"$seriesName\nS${seasonNumber}E${episodeNumber}- $episodeName"
					} else {
						item.name ?: ""
					}
				}
				else -> item.name ?: ""
			}

			Text(
				text = displayText,
				color = if (isCardFocused) style.cardTextFocused else style.cardText,
				style = style.cardTextStyle ?: MaterialTheme.typography.bodyMedium,
				maxLines = 2,
				overflow = if (style.cardTextStyle != null) TextOverflow.Ellipsis else TextOverflow.Clip,
			)
		}
	}
}

/**
 * The colours, shapes and text of the search page. The legacy Classic look keeps the page as it was
 * ([classicSearchStyle]), the looks get their colours and font from [JellyfinTheme] ([lookSearchStyle]).
 */
@Immutable
internal data class SearchStyle(
	val text: Color,
	val textSecondary: Color,
	val messageTitle: TextStyle?,
	val messageBody: TextStyle?,
	val buttonBackground: Color,
	val buttonBackgroundFocused: Color,
	val buttonBorder: Color,
	val buttonBorderFocused: Color,
	val buttonIcon: Color,
	val buttonIconFocused: Color,
	val voiceIconFocused: Color,
	val fieldText: TextStyle,
	val fieldPlaceholder: Color,
	val fieldPlaceholderStyle: TextStyle?,
	val fieldIcon: Color,
	val fieldIconFocused: Color,
	val fieldCursor: Color,
	val fieldBorder: Color,
	val fieldBorderFocused: Color,
	val fieldContainer: Color,
	val fieldContainerFocused: Color,
	val fieldShape: Shape,
	val groupTitle: TextStyle?,
	val groupTitleUppercase: Boolean,
	val groupSpacing: Dp,
	val cardShape: Shape,
	val cardBorderShape: Shape,
	val cardBorderWidth: Dp,
	val cardBorder: Color,
	val cardBorderFocused: Color,
	val cardFocusScale: Float,
	val cardPlaceholder: Color?,
	val cardFocusBar: Color?,
	val cardText: Color,
	val cardTextFocused: Color,
	val cardTextStyle: TextStyle?,
	val cardTextPadding: Dp,
)

@Composable
private fun rememberSearchStyle(): SearchStyle {
	val look = JellyfinTheme.look
	val colors = JellyfinTheme.colorScheme
	val context = LocalContext.current
	return remember(look, colors, context) {
		if (look == HomeStyle.CLASSIC) classicSearchStyle(context) else lookSearchStyle(look, colors)
	}
}

/**
 * The search page as it always was.
 */
private fun classicSearchStyle(context: Context): SearchStyle {
	val typedArray = context.obtainStyledAttributes(intArrayOf(R.attr.focusBorderColor))
	val focusBorder = Color(typedArray.getColor(0, Color.White.toArgb()))
	typedArray.recycle()

	return SearchStyle(
		text = Color.White,
		textSecondary = Color.Gray,
		messageTitle = null,
		messageBody = null,
		buttonBackground = Color.White.copy(alpha = 0.08f),
		buttonBackgroundFocused = Color.White,
		buttonBorder = Color.Gray.copy(alpha = 0.5f),
		buttonBorderFocused = Color.White,
		buttonIcon = Color.White,
		buttonIconFocused = Color.Black,
		voiceIconFocused = Color.Red,
		fieldText = TextStyle(fontSize = 18.sp, color = Color.White),
		fieldPlaceholder = Color.Gray,
		fieldPlaceholderStyle = null,
		fieldIcon = Color.Gray,
		fieldIconFocused = Color.White,
		fieldCursor = Color.White,
		fieldBorder = Color.Gray.copy(alpha = 0.5f),
		fieldBorderFocused = Color.White,
		fieldContainer = Color.White.copy(alpha = 0.08f),
		fieldContainerFocused = Color.White.copy(alpha = 0.15f),
		fieldShape = RoundedCornerShape(8.dp),
		groupTitle = null,
		groupTitleUppercase = true,
		groupSpacing = 34.dp,
		cardShape = RoundedCornerShape(2.dp),
		cardBorderShape = RoundedCornerShape(3.dp),
		cardBorderWidth = 2.dp,
		cardBorder = Color.White.copy(alpha = 0.2f),
		cardBorderFocused = focusBorder,
		cardFocusScale = 1.10f,
		cardPlaceholder = null,
		cardFocusBar = null,
		cardText = Color.White,
		cardTextFocused = Color.White,
		cardTextStyle = null,
		cardTextPadding = 15.dp,
	)
}

/**
 * The search page in [look]: the field and buttons like the look's buttons, the result rows like its home rows (the
 * tiles' corners and focus, the row titles), all in the look's colours and font.
 */
private fun lookSearchStyle(look: HomeStyle, colors: ColorScheme): SearchStyle {
	val font = lookFontFamily(look)
	val radius = when (look) {
		HomeStyle.NOCTURNE -> 2.dp
		else -> 6.dp
	}
	val rowTitle = when (look) {
		HomeStyle.LUMINA -> TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.onBackground)
		HomeStyle.NOCTURNE -> TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.onBackground)
		else -> TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.onBackground)
	}
	val cardText = TextStyle(
		fontFamily = font,
		fontWeight = if (look == HomeStyle.LUMINA) FontWeight.Bold else FontWeight.Normal,
		fontSize = if (look == HomeStyle.LUMINA) 13.sp else 12.sp,
		lineHeight = 16.sp,
	)

	return SearchStyle(
		text = colors.onBackground,
		textSecondary = colors.onBackgroundSecondary,
		messageTitle = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 22.sp),
		messageBody = TextStyle(fontFamily = font, fontSize = 15.sp),
		buttonBackground = colors.button,
		buttonBackgroundFocused = colors.buttonFocused,
		buttonBorder = Color.Transparent,
		buttonBorderFocused = colors.buttonFocused,
		buttonIcon = colors.onButton,
		buttonIconFocused = colors.onButtonFocused,
		voiceIconFocused = colors.onButtonFocused,
		fieldText = TextStyle(fontFamily = font, fontSize = 18.sp, color = colors.onBackground),
		fieldPlaceholder = colors.onBackgroundSecondary,
		fieldPlaceholderStyle = TextStyle(fontFamily = font, fontSize = 18.sp),
		fieldIcon = colors.onBackgroundSecondary,
		fieldIconFocused = colors.onBackground,
		fieldCursor = colors.focus,
		fieldBorder = Color.Transparent,
		fieldBorderFocused = colors.focus,
		fieldContainer = colors.surface,
		fieldContainerFocused = colors.surface,
		fieldShape = when (look) {
			HomeStyle.LUMINA -> RoundedCornerShape(percent = 50)
			HomeStyle.NOCTURNE -> RoundedCornerShape(6.dp)
			else -> RoundedCornerShape(4.dp)
		},
		groupTitle = rowTitle,
		groupTitleUppercase = false,
		groupSpacing = 24.dp,
		cardShape = RoundedCornerShape(radius),
		cardBorderShape = RoundedCornerShape(radius),
		cardBorderWidth = when (look) {
			HomeStyle.LUMINA -> 3.dp
			else -> 2.dp
		},
		cardBorder = Color.Transparent,
		// Nocturne shows the bar under the card instead of an outline
		cardBorderFocused = if (look == HomeStyle.NOCTURNE) Color.Transparent else colors.focus,
		cardFocusScale = when (look) {
			HomeStyle.LUMINA -> 1.08f
			else -> 1.05f
		},
		cardPlaceholder = colors.surface,
		cardFocusBar = if (look == HomeStyle.NOCTURNE) colors.accent else null,
		cardText = colors.onBackgroundSecondary,
		cardTextFocused = colors.onBackground,
		cardTextStyle = cardText,
		cardTextPadding = 10.dp,
	)
}
