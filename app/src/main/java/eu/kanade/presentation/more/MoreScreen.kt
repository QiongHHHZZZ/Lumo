package eu.kanade.presentation.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.luma.di.appGraph
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.more.settings.screen.SettingsMainScreen
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.Storage
import mihon.icons.materialsymbols.roundedfilled.Extension
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MoreScreen(
    downloadQueueStateProvider: () -> DownloadQueueState,
    onClickDownloadQueue: () -> Unit,
    onClickCategories: () -> Unit,
    onClickExtensions: () -> Unit,
    onClickDataAndStorage: () -> Unit,
    onClickSetting: (VoyagerScreen) -> Unit,
    onClickSettingsSearch: () -> Unit,
    onClickAbout: () -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    val query = searchQuery.orEmpty().trim()

    Scaffold(
        topBar = { scrollBehavior ->
            SearchToolbar(
                titleContent = { AppBarTitle(stringResource(MR.strings.label_more)) },
                searchQuery = searchQuery,
                onChangeSearchQuery = { searchQuery = it },
                placeholderText = stringResource(MR.strings.action_search_settings),
                onSearch = {
                    searchQuery = null
                    onClickSettingsSearch()
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val downloadQueueState = downloadQueueStateProvider()
        val context = LocalContext.current

        // 插件有新版本时在这一行标出数量，数字和「更多」标签上的角标同源。
        val extensionUpdates by context.appGraph.sourcePreferences.extensionUpdatesCount
            .changes()
            .collectAsState(initial = context.appGraph.sourcePreferences.extensionUpdatesCount.get())

        val manageRows = buildList {
            add(
                MoreRow(
                    title = stringResource(MR.strings.label_download_queue),
                    subtitle = when (downloadQueueState) {
                        DownloadQueueState.Stopped -> null
                        is DownloadQueueState.Paused -> {
                            val pending = downloadQueueState.pending
                            if (pending == 0) {
                                stringResource(MR.strings.paused)
                            } else {
                                "${stringResource(MR.strings.paused)} • ${
                                    pluralStringResource(
                                        MR.plurals.download_queue_summary,
                                        count = pending,
                                        pending,
                                    )
                                }"
                            }
                        }
                        is DownloadQueueState.Downloading -> {
                            val pending = downloadQueueState.pending
                            pluralStringResource(MR.plurals.download_queue_summary, count = pending, pending)
                        }
                    },
                    icon = MaterialSymbols.Rounded.Download,
                    onClick = onClickDownloadQueue,
                ),
            )
            add(
                MoreRow(
                    title = stringResource(MR.strings.categories),
                    icon = MaterialSymbols.AutoMirroredRounded.Label,
                    onClick = onClickCategories,
                ),
            )
            add(
                MoreRow(
                    title = stringResource(MR.strings.label_extensions),
                    icon = MaterialSymbols.RoundedFilled.Extension,
                    badgeCount = extensionUpdates,
                    onClick = onClickExtensions,
                ),
            )
            add(
                MoreRow(
                    title = stringResource(MR.strings.label_data_storage),
                    icon = MaterialSymbols.Rounded.Storage,
                    onClick = onClickDataAndStorage,
                ),
            )
        }

        val settingsRows = buildList {
            SettingsMainScreen.items.forEach { item ->
                add(
                    MoreRow(
                        title = stringResource(item.titleRes),
                        subtitle = item.formatSubtitle(),
                        icon = item.icon,
                        onClick = { onClickSetting(item.screen) },
                    ),
                )
            }
            add(
                MoreRow(
                    title = stringResource(MR.strings.pref_category_about),
                    icon = MaterialSymbols.Rounded.Info,
                    onClick = onClickAbout,
                ),
            )
        }

        val visibleManage = manageRows.filter { it.matches(query) }
        val visibleSettings = settingsRows.filter { it.matches(query) }
        val manageTitle = stringResource(MR.strings.more_category_manage)
        val settingsTitle = stringResource(MR.strings.label_settings)
        val noResultsText = stringResource(MR.strings.no_results_found)

        ScrollbarLazyColumn(contentPadding = contentPadding) {
            if (visibleManage.isNotEmpty()) {
                moreSection(manageTitle, visibleManage, topSpacing = 8.dp)
            }
            if (visibleSettings.isNotEmpty()) {
                moreSection(
                    title = settingsTitle,
                    rows = visibleSettings,
                    topSpacing = if (visibleManage.isEmpty()) 8.dp else 20.dp,
                )
            }
            if (visibleManage.isEmpty() && visibleSettings.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = noResultsText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private data class MoreRow(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val badgeCount: Int = 0,
    val onClick: () -> Unit,
) {
    fun matches(query: String): Boolean {
        if (query.isEmpty()) return true
        return title.contains(query, ignoreCase = true) || subtitle?.contains(query, ignoreCase = true) == true
    }
}

private fun LazyListScope.moreSection(title: String, rows: List<MoreRow>, topSpacing: Dp) {
    item {
        Spacer(Modifier.height(topSpacing))
        MoreSectionTitle(title)
        Spacer(Modifier.height(8.dp))
    }
    item {
        MoreCard {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    MoreDivider()
                }
                MoreItem(
                    title = row.title,
                    subtitle = row.subtitle,
                    icon = row.icon,
                    widget = if (row.badgeCount > 0) {
                        { Badge { Text(row.badgeCount.toString()) } }
                    } else {
                        null
                    },
                    onClick = row.onClick,
                )
            }
        }
    }
}

@Composable
private fun MoreSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 24.dp),
    )
}

@Composable
private fun MoreCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        content = content,
    )
}

@Composable
private fun MoreItem(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    widget: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        widget?.invoke()
    }
}

@Composable
private fun MoreDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
}
