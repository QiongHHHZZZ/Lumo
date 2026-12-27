package eu.kanade.tachiyomi.ui.browse.source.browse

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import app.luma.feature.migration.dialog.MigrateMangaDialog
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.BrowseSourceContent
import eu.kanade.presentation.browse.components.RemoveMangaDialog
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.roundedfilled.Favorite
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The manga grid of a source page, shared by the browse tab home page and the full source screen.
 */
@Composable
fun BrowseSourceMangaList(
    viewModel: BrowseSourceViewModel,
    state: BrowseSourceViewModel.State,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    columns: GridCells? = null,
) {
    val source = state.source ?: return
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val onWebViewClick: () -> Unit = f@{
        val httpSource = source as? HttpSource ?: return@f
        navigator.push(
            WebViewScreen(
                url = httpSource.getHomeUrl(),
                initialTitle = httpSource.name,
                sourceId = httpSource.id,
            ),
        )
    }

    BrowseSourceContent(
        source = source,
        mangaList = viewModel.mangaPagerFlowFlow.collectAsLazyPagingItems(),
        columns = columns ?: viewModel.getColumnsPreference(LocalConfiguration.current.orientation),
        displayMode = viewModel.displayMode,
        snackbarHostState = snackbarHostState,
        contentPadding = contentPadding,
        onWebViewClick = onWebViewClick,
        onMangaClick = { navigator.push(MangaScreen(it.id, true)) },
        onMangaLongClick = { manga ->
            scope.launch(Dispatchers.IO) {
                val duplicates = viewModel.getDuplicateLibraryManga(manga)
                when {
                    manga.favorite -> viewModel.setDialog(BrowseSourceViewModel.Dialog.RemoveManga(manga))
                    duplicates.isNotEmpty() -> viewModel.setDialog(
                        BrowseSourceViewModel.Dialog.AddDuplicateManga(manga, duplicates),
                    )
                    else -> viewModel.addFavorite(manga)
                }
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        },
    )
}

/**
 * The row of listing chips (popular / filter), optionally preceded by a source selector.
 */
@Composable
fun BrowseListingChipsRow(
    viewModel: BrowseSourceViewModel,
    state: BrowseSourceViewModel.State,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()

        FilterChip(
            selected = state.listing == BrowseSourceViewModel.Listing.Popular,
            onClick = {
                viewModel.resetFilters()
                viewModel.setListing(BrowseSourceViewModel.Listing.Popular)
            },
            leadingIcon = {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.Favorite,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            },
            label = { Text(text = stringResource(MR.strings.popular)) },
        )

        if (state.filters.isNotEmpty()) {
            FilterChip(
                selected = state.listing is BrowseSourceViewModel.Listing.Search,
                onClick = viewModel::openFilterSheet,
                leadingIcon = {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.FilterList,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                },
                label = { Text(text = stringResource(MR.strings.action_filter)) },
            )
        }
    }
}

@Composable
fun BrowseSourceDialogs(
    viewModel: BrowseSourceViewModel,
    state: BrowseSourceViewModel.State,
) {
    val navigator = LocalNavigator.currentOrThrow
    val onDismissRequest = { viewModel.setDialog(null) }
    when (val dialog = state.dialog) {
        is BrowseSourceViewModel.Dialog.Filter -> {
            SourceFilterDialog(
                onDismissRequest = onDismissRequest,
                filters = state.filters,
                onReset = viewModel::resetFilters,
                onFilter = { viewModel.search(filters = state.filters) },
                onUpdate = viewModel::setFilters,
            )
        }
        is BrowseSourceViewModel.Dialog.AddDuplicateManga -> {
            DuplicateMangaDialog(
                duplicates = dialog.duplicates,
                onDismissRequest = onDismissRequest,
                onConfirm = { viewModel.addFavorite(dialog.manga) },
                onOpenManga = { navigator.push(MangaScreen(it.id)) },
                onMigrate = { viewModel.setDialog(BrowseSourceViewModel.Dialog.Migrate(dialog.manga, it)) },
            )
        }

        is BrowseSourceViewModel.Dialog.Migrate -> {
            MigrateMangaDialog(
                current = dialog.current,
                target = dialog.target,
                // Initiated from the context of [dialog.target] so we show [dialog.current].
                onClickTitle = { navigator.push(MangaScreen(dialog.current.id)) },
                onDismissRequest = onDismissRequest,
            )
        }
        is BrowseSourceViewModel.Dialog.RemoveManga -> {
            RemoveMangaDialog(
                onDismissRequest = onDismissRequest,
                onConfirm = {
                    viewModel.changeMangaFavorite(dialog.manga)
                },
                mangaToRemove = dialog.manga,
            )
        }
        is BrowseSourceViewModel.Dialog.ChangeMangaCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                onDismissRequest = onDismissRequest,
                onEditCategories = { navigator.push(CategoryScreen()) },
                onConfirm = { include, _ ->
                    viewModel.changeMangaFavorite(dialog.manga)
                    viewModel.moveMangaToCategories(dialog.manga, include)
                },
            )
        }
        else -> {}
    }
}

@Composable
fun BrowseSourceSearchEvents(viewModel: BrowseSourceViewModel) {
    LaunchedEffect(viewModel) {
        BrowseSourceScreen.queryEvent.receiveAsFlow()
            .collectLatest { event ->
                when (event) {
                    is BrowseSourceScreen.SearchType.Genre -> viewModel.searchGenre(event.txt)
                    is BrowseSourceScreen.SearchType.Text -> viewModel.search(event.txt)
                }
            }
    }
}
