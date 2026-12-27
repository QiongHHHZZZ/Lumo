package eu.kanade.tachiyomi.ui.more.source

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.more.settings.screen.ExtensionSettingsScreen
import eu.kanade.presentation.more.source.SourceManagerScreen
import kotlinx.serialization.Serializable
import mihon.core.navigation.ExtensionDetailsRoute
import mihon.core.navigation.ExtensionFilterRoute
import mihon.core.navigation.ExtensionStoresRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.WebViewRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.Settings
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

/**
 * Extension management reached from Settings, so installing and uninstalling extensions lives next
 * to the rest of the configuration instead of inside Browse.
 */
@Serializable
data object ExtensionsSettingsScreen : NavKey {

    @Composable
    fun Content() {
        val navigator = LocalNavigator.current
        val viewModel = metroViewModel<SourceManagerViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val showInstalled by viewModel.showInstalled.collectAsStateWithLifecycle()
        val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

        Scaffold(
            topBar = { scrollBehavior ->
                SearchToolbar(
                    searchQuery = searchQuery,
                    onChangeSearchQuery = viewModel::search,
                    navigateUp = navigator::pop,
                    titleContent = {
                        androidx.compose.material3.Text(
                            text = stringResource(MR.strings.label_extensions),
                        )
                    },
                    actions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_settings),
                                    icon = MaterialSymbols.Rounded.Settings,
                                    onClick = { navigator.push(ExtensionSettingsScreen) },
                                ),
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_filter),
                                    icon = MaterialSymbols.Rounded.FilterList,
                                    onClick = { navigator.push(ExtensionFilterRoute) },
                                ),
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_addExtensionStore),
                                    icon = MaterialSymbols.Rounded.Add,
                                    onClick = { navigator.push(ExtensionStoresRoute) },
                                ),
                            ),
                        )
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            if (state.isLoading) {
                LoadingScreen()
            } else {
                SourceManagerScreen(
                    state = state,
                    showInstalled = showInstalled,
                    contentPadding = contentPadding,
                    onSelectTab = viewModel::setInstalledTab,
                    onRefresh = viewModel::refresh,
                    onUpdateAll = viewModel::updateAll,
                    onInstall = viewModel::install,
                    onUpdate = viewModel::update,
                    onUninstall = viewModel::uninstall,
                    onCancel = viewModel::cancel,
                    onOpenWebView = { extension ->
                        extension.sources.firstOrNull()?.let {
                            navigator.push(
                                WebViewRoute(url = it.baseUrl, initialTitle = it.name, sourceId = it.id),
                            )
                        }
                    },
                    onTrust = viewModel::trust,
                    onOpenStores = { navigator.push(ExtensionStoresRoute) },
                    onOpenDetails = { navigator.push(ExtensionDetailsRoute(it.pkgName)) },
                )
            }
        }
    }
}
