package eu.kanade.tachiyomi.ui.browse.source.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.MissingSourceScreen
import eu.kanade.presentation.browse.components.BrowseSourceToolbar
import eu.kanade.tachiyomi.source.online.HttpSource
import mihon.core.navigation.LocalAssistUrl
import mihon.core.navigation.LocalNavigator
import tachiyomi.domain.source.model.StubSource
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun BrowseSourceScreen(
    sourceId: Long,
    listingQuery: String?,
) {
    val viewModel =
        assistedMetroViewModel<BrowseSourceViewModel, BrowseSourceViewModel.Factory> {
            create(sourceId = sourceId, listingQuery = listingQuery)
        }
    val state by viewModel.state.collectAsState()
    val navigator = LocalNavigator.current
    val setAssistUrl = LocalAssistUrl.current
    val navigateUp: () -> Unit = {
        if (!state.isUserQuery && state.toolbarQuery != null) {
            viewModel.setToolbarQuery(null)
        } else {
            navigator.pop()
        }
    }

    val source = state.source
    if (source == null) {
        LoadingScreen()
        return
    }

    if (source is StubSource) {
        MissingSourceScreen(
            source = source,
            navigateUp = navigateUp,
        )
        return
    }

    LaunchedEffect(source) {
        setAssistUrl((source as? HttpSource)?.getHomeUrl())
    }

    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            Column {
                BrowseSourceToolbar(
                    searchQuery = state.toolbarQuery,
                    onSearchQueryChange = viewModel::setToolbarQuery,
                    source = source,
                    displayMode = viewModel.displayMode,
                    onDisplayModeChange = { viewModel.displayMode = it },
                    navigateUp = navigateUp,
                    onSearch = viewModel::search,
                )

                BrowseListingChipsRow(viewModel = viewModel, state = state)
                HorizontalDivider()
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { paddingValues ->
        BrowseSourceMangaList(
            viewModel = viewModel,
            state = state,
            contentPadding = paddingValues,
            snackbarHostState = snackbarHostState,
        )
    }

    BrowseSourceDialogs(viewModel = viewModel, state = state)
    BrowseSourceSearchEvents(viewModel = viewModel)
}

data class BrowseSearchEvent(val query: String, val genre: Boolean = false)
