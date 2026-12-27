package eu.kanade.tachiyomi.ui.browse.source

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.delay
import eu.kanade.presentation.browse.SourceOptionsDialog
import eu.kanade.presentation.browse.SourcesScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Sources page of the browse tab: the original source list.
 * Tapping a source opens it as a full screen, just like before.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseSourcesPage(
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
) {
    val navigator = LocalNavigator.currentOrThrow
    val viewModel = metroViewModel<SourcesViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val layoutDirection = LocalLayoutDirection.current

    // Keep the indicator up long enough to be seen: the source list reloads from
    // the database in a few milliseconds and would otherwise flash and vanish.
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(500)
            isRefreshing = false
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            isRefreshing = true
            viewModel.refresh()
        },
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
    ) {
        SourcesScreen(
            state = state,
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection),
                top = 0.dp,
                end = contentPadding.calculateEndPadding(layoutDirection),
                bottom = contentPadding.calculateBottomPadding(),
            ),
            onClickItem = { source, listing ->
                navigator.push(BrowseSourceScreen(source.id, listing.query))
            },
            onClickPin = viewModel::togglePin,
            onLongClickItem = viewModel::showSourceDialog,
        )
    }

    state.dialog?.let { dialog ->
        val source = dialog.source
        SourceOptionsDialog(
            source = source,
            onClickPin = {
                viewModel.togglePin(source)
                viewModel.closeDialog()
            },
            onClickDisable = {
                viewModel.toggleSource(source)
                viewModel.closeDialog()
            },
            onDismiss = viewModel::closeDialog,
        )
    }

    val internalErrString = stringResource(MR.strings.internal_error)
    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                SourcesViewModel.Event.FailedFetchingSources -> {
                    launch { snackbarHostState.showSnackbar(internalErrString) }
                }
            }
        }
    }
}
