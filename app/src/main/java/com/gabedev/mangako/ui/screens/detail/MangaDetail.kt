package com.gabedev.mangako.ui.screens.detail

import android.os.SystemClock

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import com.gabedev.mangako.data.local.CoverLanguage
import com.gabedev.mangako.data.local.getCoverLanguage
import androidx.compose.foundation.combinedClickable
import com.gabedev.mangako.ui.theme.LocalAppDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarDefaults.ScreenOffset
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import com.gabedev.mangako.R
import com.gabedev.mangako.core.Utils
import com.gabedev.mangako.data.local.CollectionEdition
import com.gabedev.mangako.data.local.getConfigText
import com.gabedev.mangako.data.local.saveConfigText
import com.gabedev.mangako.data.model.Manga
import com.gabedev.mangako.data.model.Volume
import com.gabedev.mangako.data.repository.LibraryRepository
import com.gabedev.mangako.data.repository.MangaDexRepository
import com.gabedev.mangako.ui.components.ConfirmDialog
import com.gabedev.mangako.ui.components.CustomLoadingIndicator
import com.gabedev.mangako.ui.components.ListGridSwitch
import com.gabedev.mangako.ui.components.MangaCard
import com.gabedev.mangako.ui.components.MangaCoverImage
import com.gabedev.mangako.ui.components.MangaListItem
import com.gabedev.mangako.ui.TestTags
import com.gabedev.mangako.ui.screens.detail.covertheme.CoverTheme
import com.gabedev.mangako.ui.screens.detail.covertheme.LocalCoverTheme
import com.gabedev.mangako.ui.screens.detail.covertheme.generateCoverTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

internal fun filterVolumes(
    volumes: List<Volume>,
    showSpecialEditions: Boolean,
    showNotOwnedOnly: Boolean,
    collectionEdition: String? = null,
): List<Volume> {
    var result = volumes
    if (!showSpecialEditions) {
        result = result.filterNot { CollectionEdition.isEffectiveSpecial(it, collectionEdition) }
    }
    if (showNotOwnedOnly) result = result.filter { !it.owned }
    return result
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterialApi::class)
@Composable
fun MangaDetail(
    manga: Manga,
    apiRepository: MangaDexRepository,
    localRepository: LibraryRepository,
    backStackEntry: NavBackStackEntry,
    modifier: Modifier = Modifier
) {
    var specialCoverFilter by remember { mutableStateOf(false) }
    var notOwnedFilter by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val coverLanguageFlow = remember(context) { context.getCoverLanguage() }
    val coverLanguage by coverLanguageFlow.collectAsState(initial = null)
    val viewModeFlow = remember { context.getConfigText() }
    val viewMode by viewModeFlow.collectAsState(initial = "list")
    val viewModel: MangaDetailViewModel = viewModel(
        viewModelStoreOwner = backStackEntry,
        factory = MangaDetailViewModelFactory(apiRepository, localRepository, manga)
    )
    val mangaState by viewModel.mangaState.collectAsState()
    val volumeList by viewModel.volumeList.collectAsState()
    val globalCoverLanguage = coverLanguage ?: CoverLanguage.JAPANESE
    val selectedCoverLanguage = mangaState.coverLanguage
        ?.let(CoverLanguage::fromStored)
        ?: globalCoverLanguage
    val activeCollectionEdition = CollectionEdition.normalize(mangaState.collectionEdition)
    val availableEditions = remember(volumeList) {
        CollectionEdition.availableEditions(volumeList)
    }
    val editionLanguages = remember(volumeList) {
        CollectionEdition.availableLanguagesByEdition(volumeList)
    }
    val editionOptions = remember(availableEditions, activeCollectionEdition) {
        buildList {
            add(CollectionEdition.STANDARD)
            addAll(availableEditions.filterNot { it == CollectionEdition.STANDARD })
            if (activeCollectionEdition != null && activeCollectionEdition !in this) {
                add(activeCollectionEdition)
            }
        }
    }
    val effectiveVolumeCount = remember(mangaState, volumeList, selectedCoverLanguage) {
        CollectionEdition.effectiveVolumeCount(
            manga = mangaState,
            volumes = CollectionEdition.filterVolumes(
                volumes = volumeList,
                coverLanguage = selectedCoverLanguage,
                originalLanguage = mangaState.originalLanguage,
                collectionEdition = mangaState.collectionEdition,
            ),
        )
    }
    val filteredVolumeList = remember(
        specialCoverFilter,
        notOwnedFilter,
        volumeList,
        selectedCoverLanguage,
        mangaState.originalLanguage,
        mangaState.collectionEdition,
    ) {
        val localizedVolumes = CollectionEdition.filterVolumes(
            volumes = volumeList,
            coverLanguage = selectedCoverLanguage,
            originalLanguage = mangaState.originalLanguage,
            collectionEdition = mangaState.collectionEdition,
        )
        filterVolumes(
            volumes = localizedVolumes,
            showSpecialEditions = specialCoverFilter,
            showNotOwnedOnly = notOwnedFilter,
            collectionEdition = mangaState.collectionEdition,
        ).sortedWith(CollectionEdition.volumeComparator(mangaState.collectionEdition))
    }
    LaunchedEffect(selectedCoverLanguage) {
        viewModel.setCoverLanguage(selectedCoverLanguage)
    }
    var mangaMoment by remember { mutableStateOf<MangaMomentScene?>(null) }
    LaunchedEffect(viewModel) {
        var lastMomentAt = 0L
        var lastScene: MangaMomentScene? = null
        viewModel.mangaMoments.collect {
            val now = SystemClock.elapsedRealtime()
            if (now - lastMomentAt < 12_000L || Random.nextFloat() >= 0.35f) return@collect
            val nextScene = MangaMomentScene.entries
                .filterNot { it == lastScene }
                .random()
            mangaMoment = nextScene
            lastScene = nextScene
            lastMomentAt = now
        }
    }
    val isCoverLoading by viewModel.isVolumeLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val canLoadMore by viewModel.noMoreVolume.collectAsState()
    val paginationPaused by viewModel.paginationPaused.collectAsState()
    val nextVolumeOffset by viewModel.nextVolumeOffset.collectAsState()
    val addResult by viewModel.addResult.collectAsState()
    val removeResult by viewModel.removeResult.collectAsState()
    val isMangaInLibrary by viewModel.isMangaInLibrary.collectAsState()
    val listState = rememberLazyGridState()
    val snackbarHostState = remember { SnackbarHostState() }
    var callBackFunction by remember { mutableStateOf({}) }
    var showDialogMangaInLibrary by remember { mutableStateOf(false) }
    val isMultiSelectActive by viewModel.isMultiSelectActive
    val isDarkMode = LocalAppDarkTheme.current
    val screenBackgroundColor = MaterialTheme.colorScheme.background.toArgb()
    val toolbarBaseColor = MaterialTheme.colorScheme.surfaceVariant.toArgb()
    var coverTheme by remember { mutableStateOf<CoverTheme?>(null) }
    var optionsMenuExpanded by remember { mutableStateOf(false) }
    var coverLanguageMenuExpanded by remember { mutableStateOf(false) }
    var editionMenuExpanded by remember { mutableStateOf(false) }
    val themedAccentColor = coverTheme?.accentColor?.let(::Color)
    val themedOnAccentColor = coverTheme?.onAccentColor?.let(::Color)
    val detailColorScheme = coverTheme?.let { theme ->
        MaterialTheme.colorScheme.copy(
            primary = Color(theme.accentColor),
            onPrimary = Color(theme.onAccentColor),
            primaryContainer = Color(theme.backdropColor),
            onPrimaryContainer = MaterialTheme.colorScheme.onSurface,
            secondaryContainer = Color(theme.accentColor),
            onSecondaryContainer = Color(theme.onAccentColor),
            tertiaryContainer = Color(theme.accentColor),
            onTertiaryContainer = Color(theme.onAccentColor),
            surfaceVariant = Color(theme.backdropColor),
        )
    } ?: MaterialTheme.colorScheme
    val themedFilterChipColors = if (themedAccentColor != null && themedOnAccentColor != null) {
        FilterChipDefaults.filterChipColors(
            selectedContainerColor = themedAccentColor,
            selectedLabelColor = themedOnAccentColor,
            selectedLeadingIconColor = themedOnAccentColor,
        )
    } else {
        FilterChipDefaults.filterChipColors()
    }

    LaunchedEffect(mangaState.coverUrl, isDarkMode, screenBackgroundColor, toolbarBaseColor) {
        val coverUrl = mangaState.coverUrl?.takeIf { it.isNotBlank() }
        coverTheme = null
        if (coverUrl != null) {
            coverTheme = runCatching {
                generateCoverTheme(
                    context = context.applicationContext,
                    coverData = coverUrl,
                    isDarkMode = isDarkMode,
                    backgroundColor = screenBackgroundColor,
                    toolbarBaseColor = toolbarBaseColor,
                )
            }.getOrNull()
        }
    }

    if (showDialogMangaInLibrary) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_manga_not_in_library_title),
            text = stringResource(R.string.dialog_manga_not_in_library_text),
            onConfirm = {
                viewModel.addMangaToLibrary(manga)
                callBackFunction()
            },
            onDismiss = {
                showDialogMangaInLibrary = false
            },
        )
    }
    var showDialogMangaNotInLibrary by remember { mutableStateOf(false) }
    if (showDialogMangaNotInLibrary) {
        ConfirmDialog(
            onConfirm = {
                viewModel.removeMangaFromLibrary()
                // Refresh the volume list after removal.
                viewModel.refreshManga()
                showDialogMangaNotInLibrary = false
            },
            onDismiss = {
                showDialogMangaNotInLibrary = false
            }
        )
    }
    val state = rememberPullToRefreshState()

    val shouldLoadMore = remember {
        derivedStateOf {
            if (canLoadMore || isCoverLoading || paginationPaused) return@derivedStateOf false
            val totalItems = listState.layoutInfo.totalItemsCount
            if (totalItems == 0) return@derivedStateOf false
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= totalItems - 3
        }
    }

    LaunchedEffect(shouldLoadMore.value, nextVolumeOffset) {
        if (shouldLoadMore.value) {
            viewModel.loadMoreVolumes()
        }
    }

    LaunchedEffect(addResult) {
        addResult?.let {
            if (it.isSuccess) {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.snackbar_manga_added),
                    duration = SnackbarDuration.Short,
                )
            } else {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.snackbar_manga_add_error),
                    duration = SnackbarDuration.Short,
                )
            }
            viewModel.clearAddResult()
        }
    }

    LaunchedEffect(removeResult) {
        removeResult?.let {
            if (it.isSuccess) {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.snackbar_manga_removed),
                    duration = SnackbarDuration.Short,
                )
            } else {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.snackbar_manga_remove_error),
                    duration = SnackbarDuration.Short,
                )
            }
            viewModel.clearRemoveResult()
        }
    }

    @Composable
    fun ToolbarTooltip(
        label: String,
        content: @Composable () -> Unit,
    ) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                positioning = TooltipAnchorPosition.Above
            ),
            tooltip = {
                PlainTooltip {
                    Text(label)
                }
            },
            state = rememberTooltipState(),
        ) {
            content()
        }
    }

    CompositionLocalProvider(LocalCoverTheme provides coverTheme) {
        MaterialTheme(colorScheme = detailColorScheme) {
            Scaffold(
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                    )
                }
            ) { contentPadding ->

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        viewModel.refreshManga()
                    },
                    state = state,
                    indicator = {
                        PullToRefreshDefaults.LoadingIndicator(
                            isRefreshing = isRefreshing,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            color = MaterialTheme.colorScheme.primary,
                            state = state,
                            modifier = Modifier
                                .align(Alignment.TopCenter),
                        )
                    },
                    modifier = Modifier.padding(contentPadding)
                ) {
                    if (isMultiSelectActive) {
                        HorizontalFloatingToolbar(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = -ScreenOffset)
                                .zIndex(1f),
                            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                            expanded = true
                        ) {
                            ToolbarTooltip(
                                label = stringResource(R.string.cd_mark_as_owned),
                            ) {
                                IconButton(
                                    onClick = {
                                        viewModel.markSelectedListAsOwned(true)
                                        viewModel.finishMultiSelect()
                                    },
                                    enabled = viewModel.selectedIds.value.isNotEmpty(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = stringResource(R.string.cd_mark_as_owned),
                                    )
                                }
                            }
                            ToolbarTooltip(
                                label = stringResource(R.string.cd_unmark_as_owned),
                            ) {
                                IconButton(
                                    onClick = {
                                        viewModel.markSelectedListAsOwned(false)
                                        viewModel.finishMultiSelect()
                                    },
                                    enabled = viewModel.selectedIds.value.isNotEmpty(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Cancel,
                                        contentDescription = stringResource(R.string.cd_unmark_as_owned),
                                    )
                                }
                            }
                            ToolbarTooltip(
                                label = stringResource(R.string.cd_stop_multi_select),
                            ) {
                                FilledIconButton(
                                    onClick = {
                                        viewModel.finishMultiSelect()
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = stringResource(R.string.cd_stop_multi_select),
                                    )
                                }
                            }
                            ToolbarTooltip(
                                label = stringResource(R.string.cd_select_all),
                            ) {
                                IconButton(
                                    onClick = {
                                        viewModel.selectAllVolumes(filteredVolumeList.map { it.id }
                                            .toSet())
                                    },
                                    enabled = viewModel.selectedIds.value.size < filteredVolumeList.size && isMultiSelectActive,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SelectAll,
                                        contentDescription = stringResource(R.string.cd_select_all),
                                    )
                                }
                            }
                            ToolbarTooltip(
                                label = stringResource(R.string.cd_deselect),
                            ) {
                                IconButton(
                                    onClick = {
                                        viewModel.clearSelection()
                                    },
                                    enabled = viewModel.selectedIds.value.isNotEmpty() && isMultiSelectActive,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Deselect,
                                        contentDescription = stringResource(R.string.cd_deselect),
                                    )
                                }
                            }
                        }
                    }

                    LazyVerticalGrid(
                        modifier = modifier
                            .fillMaxWidth()
                            .widthIn(max = 1200.dp)
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp),
                        state = listState,
                        columns = if (viewMode == "grid") {
                            if (LocalConfiguration.current.screenWidthDp >= 600) {
                                GridCells.Adaptive(160.dp)
                            } else {
                                GridCells.Fixed(3)
                            }
                        } else {
                            GridCells.Fixed(1)
                        },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(
                            key = mangaState.id,
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            MangaHeader(
                                title = mangaState.title,
                                alternativeTitle = mangaState.altTitle,
                                author = mangaState.author,
                                description = mangaState.description,
                                situation = mangaState.status,
                                coverUrl = mangaState.coverUrl,
                                volume = effectiveVolumeCount,
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val displayLocale = LocalConfiguration.current.locales[0]
                            val currentEditionLabel = if (activeCollectionEdition == null) {
                                stringResource(R.string.collection_edition_standard)
                            } else {
                                stringResource(
                                    R.string.collection_edition_decimal_format,
                                    activeCollectionEdition,
                                )
                            }
                            val currentCoverLanguageLabel = if (mangaState.coverLanguage == null) {
                                stringResource(R.string.cover_language_app_default)
                            } else if (selectedCoverLanguage == CoverLanguage.ORIGINAL) {
                                stringResource(R.string.cover_language_original)
                            } else {
                                Locale.forLanguageTag(selectedCoverLanguage.tag)
                                    .getDisplayName(displayLocale)
                                    .replaceFirstChar { ch ->
                                        if (ch.isLowerCase()) ch.titlecase(displayLocale) else ch.toString()
                                    }
                            }
                            val actionButtonHeight = 56.dp
                            val isAnyMenuExpanded = optionsMenuExpanded ||
                                editionMenuExpanded ||
                                coverLanguageMenuExpanded
                            val leadingInnerCornerRadius by animateDpAsState(
                                targetValue = if (isAnyMenuExpanded) 6.dp else 12.dp,
                                animationSpec = tween(durationMillis = 220),
                                label = "splitButtonLeadingInnerCorner",
                            )
                            val trailingInnerCornerRadius by animateDpAsState(
                                targetValue = if (isAnyMenuExpanded) 28.dp else 12.dp,
                                animationSpec = tween(durationMillis = 220),
                                label = "splitButtonTrailingInnerCorner",
                            )
                            val trailingIconEndPadding by animateDpAsState(
                                targetValue = if (isAnyMenuExpanded) 0.dp else 2.dp,
                                animationSpec = tween(durationMillis = 220),
                                label = "splitButtonIconPadding",
                            )
                            val leadingButtonShape = RoundedCornerShape(
                                topStart = 28.dp,
                                bottomStart = 28.dp,
                                topEnd = leadingInnerCornerRadius,
                                bottomEnd = leadingInnerCornerRadius,
                            )
                            val trailingButtonShape = RoundedCornerShape(
                                topStart = trailingInnerCornerRadius,
                                bottomStart = trailingInnerCornerRadius,
                                topEnd = 28.dp,
                                bottomEnd = 28.dp,
                            )
                            val outlinedBorder = BorderStroke(
                                1.dp,
                                themedAccentColor ?: MaterialTheme.colorScheme.outline,
                            )
                            val outlinedColors = themedAccentColor?.let {
                                ButtonDefaults.outlinedButtonColors(contentColor = it)
                            } ?: ButtonDefaults.outlinedButtonColors()
                            val filledColors = if (themedAccentColor != null && themedOnAccentColor != null) {
                                ButtonDefaults.buttonColors(
                                    containerColor = themedAccentColor,
                                    contentColor = themedOnAccentColor,
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isMangaInLibrary) {
                                    OutlinedButton(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(actionButtonHeight),
                                        shape = leadingButtonShape,
                                        colors = outlinedColors,
                                        border = outlinedBorder,
                                        onClick = {
                                            showDialogMangaNotInLibrary = true
                                        }
                                    ) {
                                        Icon(
                                            modifier = Modifier.padding(end = 8.dp),
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.button_remove_from_collection),
                                        )
                                        Text(
                                            text = stringResource(R.string.button_remove_from_collection),
                                            fontSize = 18.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                } else {
                                    Button(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(actionButtonHeight)
                                            .testTag(TestTags.AddToLibrary),
                                        shape = leadingButtonShape,
                                        colors = filledColors,
                                        onClick = {
                                            viewModel.addMangaToLibrary(
                                                mangaState
                                            )
                                        },
                                    ) {
                                        Icon(
                                            modifier = Modifier.padding(end = 8.dp),
                                            imageVector = Icons.Default.Add,
                                            contentDescription = stringResource(R.string.button_add_to_collection)
                                        )
                                        Text(
                                            text = stringResource(R.string.button_add_to_collection),
                                            fontSize = 18.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Box {
                                    if (isMangaInLibrary) {
                                        OutlinedButton(
                                            modifier = Modifier.size(actionButtonHeight),
                                            shape = trailingButtonShape,
                                            colors = outlinedColors,
                                            border = outlinedBorder,
                                            contentPadding = PaddingValues(0.dp),
                                            onClick = { optionsMenuExpanded = true },
                                        ) {
                                            Icon(
                                                modifier = Modifier.padding(end = trailingIconEndPadding),
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = stringResource(R.string.cd_manga_options),
                                            )
                                        }
                                    } else {
                                        Button(
                                            modifier = Modifier.size(actionButtonHeight),
                                            shape = trailingButtonShape,
                                            colors = filledColors,
                                            contentPadding = PaddingValues(0.dp),
                                            onClick = { optionsMenuExpanded = true },
                                        ) {
                                            Icon(
                                                modifier = Modifier.padding(end = trailingIconEndPadding),
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = stringResource(R.string.cd_manga_options),
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = optionsMenuExpanded,
                                        onDismissRequest = { optionsMenuExpanded = false },
                                    ) {
                                        if (availableEditions.size > 1 || activeCollectionEdition != null) {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Outlined.CollectionsBookmark,
                                                        contentDescription = null,
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                        contentDescription = null,
                                                    )
                                                },
                                                text = {
                                                    Column {
                                                        Text(stringResource(R.string.collection_edition_menu_title))
                                                        Text(
                                                            text = currentEditionLabel,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    optionsMenuExpanded = false
                                                    editionMenuExpanded = true
                                                },
                                            )
                                        }
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Language,
                                                    contentDescription = null,
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                )
                                            },
                                            text = {
                                                Column {
                                                    Text(stringResource(R.string.cover_language_menu_title))
                                                    Text(
                                                        text = currentCoverLanguageLabel,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            },
                                            onClick = {
                                                optionsMenuExpanded = false
                                                coverLanguageMenuExpanded = true
                                            },
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = editionMenuExpanded,
                                        onDismissRequest = { editionMenuExpanded = false },
                                    ) {
                                        editionOptions.forEach { edition ->
                                            val isStandard = edition == CollectionEdition.STANDARD
                                            val isSelected = if (isStandard) {
                                                activeCollectionEdition == null
                                            } else {
                                                activeCollectionEdition == edition
                                            }
                                            val label = if (isStandard) {
                                                stringResource(R.string.collection_edition_standard)
                                            } else {
                                                stringResource(
                                                    R.string.collection_edition_decimal_format,
                                                    edition,
                                                )
                                            }
                                            val languagesText = editionLanguages[edition]
                                                .orEmpty()
                                                .joinToString(", ") { tag ->
                                                    Locale.forLanguageTag(tag)
                                                        .getDisplayName(displayLocale)
                                                        .replaceFirstChar { ch ->
                                                            if (ch.isLowerCase()) ch.titlecase(displayLocale) else ch.toString()
                                                        }
                                                        .ifBlank { tag.uppercase(Locale.ROOT) }
                                                }
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(label)
                                                        if (languagesText.isNotBlank()) {
                                                            Text(
                                                                text = languagesText,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                },
                                                trailingIcon = if (isSelected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                        )
                                                    }
                                                } else {
                                                    null
                                                },
                                                onClick = {
                                                    editionMenuExpanded = false
                                                    viewModel.setCollectionEdition(
                                                        if (isStandard) null else edition,
                                                    )
                                                },
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = coverLanguageMenuExpanded,
                                        onDismissRequest = { coverLanguageMenuExpanded = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.cover_language_app_default)) },
                                            trailingIcon = if (mangaState.coverLanguage == null) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                coverLanguageMenuExpanded = false
                                                viewModel.setCoverLanguageOverride(null, globalCoverLanguage)
                                            },
                                        )
                                        CoverLanguage.entries.forEach { language ->
                                            val isSelected = mangaState.coverLanguage == language.name
                                            val label = if (language == CoverLanguage.ORIGINAL) {
                                                stringResource(R.string.cover_language_original)
                                            } else {
                                                Locale.forLanguageTag(language.tag)
                                                    .getDisplayName(displayLocale)
                                                    .replaceFirstChar { ch ->
                                                        if (ch.isLowerCase()) ch.titlecase(displayLocale) else ch.toString()
                                                    }
                                            }
                                            DropdownMenuItem(
                                                text = { Text(label) },
                                                trailingIcon = if (isSelected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                        )
                                                    }
                                                } else {
                                                    null
                                                },
                                                onClick = {
                                                    coverLanguageMenuExpanded = false
                                                    viewModel.setCoverLanguageOverride(language, globalCoverLanguage)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    onClick = { specialCoverFilter = !specialCoverFilter },
                                    colors = themedFilterChipColors,
                                    label = {
                                        Text(stringResource(R.string.label_special_editions))
                                    },
                                    selected = specialCoverFilter,
                                    leadingIcon = if (specialCoverFilter) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Done,
                                                contentDescription = stringResource(R.string.cd_done_icon),
                                                modifier = Modifier.size(FilterChipDefaults.IconSize)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                                FilterChip(
                                    onClick = { notOwnedFilter = !notOwnedFilter },
                                    colors = themedFilterChipColors,
                                    label = {
                                        Text(stringResource(R.string.label_not_owned))
                                    },
                                    selected = notOwnedFilter,
                                    leadingIcon = if (notOwnedFilter) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Done,
                                                contentDescription = stringResource(R.string.cd_done_icon),
                                                modifier = Modifier.size(FilterChipDefaults.IconSize)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.label_volumes)
                                )
                                Box {
                                    ListGridSwitch(
                                        initialMode = viewMode.ifEmpty { "list" },
                                        onChange = { selectedMode ->
                                            CoroutineScope(Dispatchers.IO).launch {
                                                context.saveConfigText(selectedMode)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        if (paginationPaused) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column {
                                    Text(stringResource(R.string.volumes_loading_paused))
                                    TextButton(
                                        onClick = { viewModel.retryVolumes() },
                                        enabled = !isCoverLoading && nextVolumeOffset < 10_000,
                                    ) {
                                        Text(stringResource(R.string.button_retry_volumes))
                                    }
                                }
                            }
                        }
                        if (filteredVolumeList.isEmpty() && !isCoverLoading && !paginationPaused) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.label_no_volumes_found),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            return@LazyVerticalGrid
                        } else {
                            items(items = filteredVolumeList, key = { it.id }) { volume ->
                                if (viewMode == "grid") {
                                    MangaCard(
                                        modifier = Modifier
                                            .testTag(TestTags.volumeCard(volume.id))
                                            .combinedClickable(
                                                onClick = {
                                                    if (!isMultiSelectActive) {
                                                        if (!isMangaInLibrary) {
                                                            callBackFunction = {
                                                                viewModel.toggleVolumeOwned(volume)
                                                                showDialogMangaInLibrary = false
                                                            }
                                                            showDialogMangaInLibrary = true
                                                            return@combinedClickable
                                                        }
                                                        viewModel.toggleVolumeOwned(volume)
                                                    } else {
                                                        viewModel.toggleSelection(volume.id)
                                                    }
                                                },
                                                onLongClick = {
                                                    if (!isMultiSelectActive) {
                                                        viewModel.toggleSelection(volume.id)
                                                    }
                                                }
                                            ),
                                        title = mangaState.title,
                                        coverUrl = volume.coverUrl,
                                        owned = volume.owned,
                                        isVolumeCard = true,
                                        selected = viewModel.selectedIds.value.contains(volume.id),
                                        volume = CollectionEdition.displayVolumeNumber(volume, mangaState.collectionEdition),
                                        volumeLocale = volume.locale,
                                        isSpecialEdition = CollectionEdition.isEffectiveSpecial(volume, mangaState.collectionEdition),
                                    )
                                } else {
                                    MangaListItem(
                                        modifier = Modifier
                                            .testTag(TestTags.volumeCard(volume.id))
                                            .combinedClickable(
                                                onClick = {
                                                    if (!isMultiSelectActive) {
                                                        if (!isMangaInLibrary) {
                                                            callBackFunction = {
                                                                viewModel.toggleVolumeOwned(volume)
                                                                showDialogMangaInLibrary = false
                                                            }
                                                            showDialogMangaInLibrary = true
                                                            return@combinedClickable
                                                        }
                                                        viewModel.toggleVolumeOwned(volume)
                                                    } else {
                                                        viewModel.toggleSelection(volume.id)
                                                    }
                                                },
                                                onLongClick = {
                                                    if (!isMultiSelectActive) {
                                                        viewModel.toggleSelection(volume.id)
                                                    }
                                                }
                                            ),
                                        coverUrl = volume.coverUrl,
                                        title = stringResource(
                                            R.string.label_volume_format,
                                            Utils.handleVolumeLabel(
                                                CollectionEdition.displayVolumeNumber(volume, mangaState.collectionEdition),
                                                volume.locale,
                                                CollectionEdition.isEffectiveSpecial(volume, mangaState.collectionEdition)
                                            )
                                        ),
                                        selected = viewModel.selectedIds.value.contains(volume.id),
                                        owned = volume.owned,
                                    )
                                }
                            }
                        }
                        if (isCoverLoading) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CustomLoadingIndicator(
                                        Modifier
                                            .width(50.dp)
                                            .height(50.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.label_loading_covers),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    mangaMoment?.let { scene ->
                        MangaMomentOverlay(
                            scene = scene,
                            onFinished = { mangaMoment = null },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 112.dp)
                                .zIndex(2f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MangaHeader(
    modifier: Modifier = Modifier,
    title: String,
    alternativeTitle: String? = null,
    author: String? = null,
    description: String,
    situation: String? = null,
    coverUrl: String? = null,
    volume: Int? = null,
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 8.dp)
            .fillMaxWidth(),
        color = Color.Transparent,
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MangaCoverImage(
                    imageUrl = coverUrl,
                    modifier = Modifier.height(190.dp),
                    contentDescription = title
                )
                Column {
                    Column {
                        SimpleText(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!alternativeTitle.isNullOrBlank() &&
                            !alternativeTitle.trim().equals(title.trim(), ignoreCase = true)
                        ) {
                            SimpleText(
                                text = alternativeTitle,
                            )
                        }
                    }
                    Column {
                        SimpleText(
                            text = if (author != null) stringResource(
                                R.string.header_author,
                                author
                            ) else stringResource(R.string.header_author_unknown),
                        )
                        SimpleText(
                            text = if (situation != null) stringResource(
                                R.string.header_status,
                                situation
                            ) else stringResource(R.string.header_status_unknown),
                        )
                        SimpleText(
                            text = if (volume != null) stringResource(
                                R.string.header_volumes,
                                volume.toString()
                            ) else stringResource(R.string.header_volumes_na),
                        )
                    }
                }
            }
            ExpandableDescription(
                text = description.ifBlank { stringResource(R.string.manga_description_unavailable) },
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
        }
    }
}

@Composable
fun ExpandableDescription(
    modifier: Modifier = Modifier,
    text: String,
) {
    var expanded by remember { mutableStateOf(false) }
    var canExpand by remember(text) { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { textLayoutResult ->
                if (!expanded) {
                    canExpand = textLayoutResult.hasVisualOverflow
                }
            },
            modifier = Modifier.padding(bottom = 4.dp)
        )
        if (canExpand || expanded) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = stringResource(
                        if (expanded) R.string.button_show_less else R.string.button_show_more
                    )
                )
            }
        }
    }
}

@Composable
fun SimpleText(
    modifier: Modifier = Modifier,
    text: String,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 5,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(end = 16.dp, bottom = 4.dp)
    )
}
