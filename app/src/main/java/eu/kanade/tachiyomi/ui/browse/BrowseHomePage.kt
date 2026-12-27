package eu.kanade.tachiyomi.ui.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.MissingSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseListingChipsRow
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceDialogs
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceMangaList
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceSearchEvents
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel.Listing
import tachiyomi.domain.source.model.StubSource
import tachiyomi.presentation.core.screens.LoadingScreen

/**
 * Home page of the browse tab: shows one chosen source directly.
 *
 * The source selector lives in the top bar (first tab = current source with a dropdown).
 */
@Composable
fun BrowseHomePage(
    sourceId: Long,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
) {
    val viewModel = assistedMetroViewModel<BrowseSourceViewModel, BrowseSourceViewModel.Factory> {
        create(sourceId = sourceId, listingQuery = Listing.Popular.query)
    }
    val state by viewModel.state.collectAsState()
    val source = state.source

    if (source == null) {
        LoadingScreen()
        return
    }
    if (source is StubSource) {
        MissingSourceScreen(source = source, navigateUp = {})
        return
    }

    Column(
        modifier = Modifier.padding(top = contentPadding.calculateTopPadding()),
    ) {
        BrowseListingChipsRow(
            viewModel = viewModel,
            state = state,
        )

        BrowseSourceMangaList(
            viewModel = viewModel,
            state = state,
            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
            snackbarHostState = snackbarHostState,
            columns = viewModel.getHomeColumnsPreference(LocalConfiguration.current.orientation),
        )
    }

    BrowseSourceDialogs(viewModel = viewModel, state = state)
    BrowseSourceSearchEvents(viewModel = viewModel)
}
