package eu.kanade.tachiyomi.ui.browse

import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.luma.di.appGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.components.RadioMenuItem
import eu.kanade.presentation.util.Tab
import eu.kanade.presentation.util.rememberAnimatedVectorPainter
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.browse.source.BrowseSourcesPage
import eu.kanade.tachiyomi.ui.browse.source.SourcesFilterScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredroundedfilled.ViewList
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.TravelExplore
import mihon.icons.materialsymbols.roundedfilled.ViewCompact
import mihon.icons.materialsymbols.roundedfilled.ViewModule
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

/**
 * Browse tab with two swipeable pages:
 *  - Home: manga from one chosen source; the top bar's first tab is also the source selector
 *  - Sources: the original source list, tapping a source opens it as before
 */
data object BrowseTab : Tab {

    private enum class Page { HOME, SOURCES }

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            val enter = AnimatedImageVector.animatedVectorResource(R.drawable.animated_browse_enter)
            val exit = AnimatedImageVector.animatedVectorResource(R.drawable.animated_browse_exit)
            return TabOptions(
                index = 3u,
                title = stringResource(MR.strings.browse),
                icon = rememberAnimatedVectorPainter(enter, exit, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(GlobalSearchScreen())
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val sourcePreferences = remember(context) { context.appGraph.sourcePreferences }
        val homeSourceId by sourcePreferences.browseSourceId.changes()
            .collectAsState(initial = sourcePreferences.browseSourceId.get())
        val sources by metroViewModel<BrowseHomeViewModel>()
            .sources.collectAsStateWithLifecycle()
        val resolvedSource = sources.firstOrNull { it.id == homeSourceId }
            ?: sources.firstOrNull()
        val displayMode by sourcePreferences.sourceDisplayMode.changes()
            .collectAsState(initial = sourcePreferences.sourceDisplayMode.get())
        var displayModeMenuExpanded by remember { mutableStateOf(false) }

        val pages = Page.entries
        val pagerState = rememberPagerState { pages.size }
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    titleContent = {
                        BrowsePageSwitch(
                            currentPage = pagerState.currentPage,
                            selectedSourceId = resolvedSource?.id,
                            sources = sources,
                            onSelectPage = { page ->
                                scope.launch { pagerState.scrollToPage(page.ordinal) }
                            },
                            onSelectSource = { id ->
                                sourcePreferences.browseSourceId.set(id)
                                scope.launch { pagerState.scrollToPage(Page.HOME.ordinal) }
                            },
                        )
                    },
                    actions = {
                        AppBarActions(
                            buildList {
                                if (pages[pagerState.currentPage] == Page.HOME) {
                                    add(
                                        AppBar.Action(
                                            title = stringResource(MR.strings.action_display_mode),
                                            icon = when (displayMode) {
                                                LibraryDisplayMode.List ->
                                                    MaterialSymbols.AutoMirroredRoundedFilled.ViewList
                                                LibraryDisplayMode.ComfortableGrid ->
                                                    MaterialSymbols.RoundedFilled.ViewModule
                                                LibraryDisplayMode.CompactGrid,
                                                LibraryDisplayMode.CoverOnlyGrid,
                                                -> MaterialSymbols.RoundedFilled.ViewCompact
                                            },
                                            onClick = { displayModeMenuExpanded = true },
                                        ),
                                    )
                                }
                                if (pages[pagerState.currentPage] == Page.SOURCES) {
                                    add(
                                        AppBar.Action(
                                            title = stringResource(MR.strings.action_filter),
                                            icon = MaterialSymbols.Rounded.FilterList,
                                            onClick = { navigator.push(SourcesFilterScreen()) },
                                        ),
                                    )
                                }
                                // Keep search rightmost.
                                add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_global_search),
                                        icon = MaterialSymbols.Rounded.TravelExplore,
                                        onClick = { navigator.push(GlobalSearchScreen()) },
                                    ),
                                )
                            },
                        )
                        if (pages[pagerState.currentPage] == Page.HOME) {
                            DropdownMenu(
                                expanded = displayModeMenuExpanded,
                                onDismissRequest = { displayModeMenuExpanded = false },
                            ) {
                                RadioMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(
                                                MR.strings.action_display_comfortable_grid,
                                            ),
                                        )
                                    },
                                    isChecked = displayMode == LibraryDisplayMode.ComfortableGrid,
                                ) {
                                    displayModeMenuExpanded = false
                                    sourcePreferences.sourceDisplayMode.set(
                                        LibraryDisplayMode.ComfortableGrid,
                                    )
                                }
                                RadioMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(MR.strings.action_display_grid),
                                        )
                                    },
                                    isChecked = displayMode == LibraryDisplayMode.CompactGrid,
                                ) {
                                    displayModeMenuExpanded = false
                                    sourcePreferences.sourceDisplayMode.set(
                                        LibraryDisplayMode.CompactGrid,
                                    )
                                }
                                RadioMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(MR.strings.action_display_list),
                                        )
                                    },
                                    isChecked = displayMode == LibraryDisplayMode.List,
                                ) {
                                    displayModeMenuExpanded = false
                                    sourcePreferences.sourceDisplayMode.set(
                                        LibraryDisplayMode.List,
                                    )
                                }
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { contentPadding ->
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.Top,
            ) { index ->
                Box(modifier = Modifier.fillMaxSize()) {
                    when (pages[index]) {
                        Page.HOME -> if (resolvedSource != null) {
                            key(resolvedSource.id) {
                                BrowseHomePage(
                                    sourceId = resolvedSource.id,
                                    contentPadding = contentPadding,
                                    snackbarHostState = snackbarHostState,
                                )
                            }
                        } else {
                            LoadingScreen()
                        }

                        Page.SOURCES -> BrowseSourcesPage(
                            contentPadding = contentPadding,
                            snackbarHostState = snackbarHostState,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun BrowsePageSwitch(
        currentPage: Int,
        selectedSourceId: Long?,
        sources: List<Source>,
        onSelectPage: (Page) -> Unit,
        onSelectSource: (Long) -> Unit,
    ) {
        var menuExpanded by remember { mutableStateOf(false) }
        val onHome = currentPage == Page.HOME.ordinal

        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                TabLabel(
                    selected = onHome,
                    onClick = {
                        onSelectPage(Page.HOME)
                        menuExpanded = true
                    },
                ) {
                    Text(
                        text = stringResource(MR.strings.browse_home),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (onHome) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (onHome) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Icon(
                        imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    sources.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(text = item.name) },
                            trailingIcon = {
                                if (item.id == selectedSourceId) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Check,
                                        contentDescription = null,
                                    )
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                onSelectSource(item.id)
                            },
                        )
                    }
                }
            }

            TabLabel(
                selected = !onHome,
                onClick = { onSelectPage(Page.SOURCES) },
            ) {
                Text(
                    text = stringResource(MR.strings.label_sources),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (!onHome) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (!onHome) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }

    @Composable
    private fun TabLabel(
        selected: Boolean,
        onClick: () -> Unit,
        content: @Composable RowScope.() -> Unit,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Tab, onClick = onClick)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 3.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    ),
            )
        }
    }
}
