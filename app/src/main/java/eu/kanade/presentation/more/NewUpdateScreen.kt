package eu.kanade.presentation.more

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MarkdownRender
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.more.NewUpdateScreenModel
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.UpdateDisabled
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun NewUpdateScreen(
    versionName: String,
    changelogInfo: String,
    stage: NewUpdateScreenModel.Stage,
    downloadProgress: () -> Int,
    onAcceptUpdate: () -> Unit,
    onRejectUpdate: () -> Unit,
    onSkipUpdate: () -> Unit,
) {
    var showSkipDialog by remember { mutableStateOf(false) }
    if (showSkipDialog) {
        val dismiss = { showSkipDialog = false }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(text = stringResource(MR.strings.update_check_skip_title, versionName)) },
            text = { Text(text = stringResource(MR.strings.update_check_skip_message)) },
            dismissButton = {
                TextButton(onClick = dismiss) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dismiss()
                        onSkipUpdate()
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_ok))
                }
            },
        )
    }

    Scaffold(
        bottomBar = {
            UpdateActionsBar(
                stage = stage,
                downloadProgress = downloadProgress,
                onAcceptUpdate = onAcceptUpdate,
                onRejectUpdate = onRejectUpdate,
                onSkipClick = { showSkipDialog = true },
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))

            Image(
                painter = painterResource(R.drawable.ic_lumo),
                contentDescription = null,
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = stringResource(MR.strings.update_check_new_version),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
                Text(
                    text = versionName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(16.dp),
            ) {
                Text(
                    text = stringResource(MR.strings.update_check_changelog),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(12.dp))
                MarkdownRender(
                    content = changelogInfo,
                    flavour = remember { GFMFlavourDescriptor() },
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun UpdateActionsBar(
    stage: NewUpdateScreenModel.Stage,
    downloadProgress: () -> Int,
    onAcceptUpdate: () -> Unit,
    onRejectUpdate: () -> Unit,
    onSkipClick: () -> Unit,
) {
    val progress = downloadProgress().coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (stage == NewUpdateScreenModel.Stage.Downloading) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        }

        if (stage == NewUpdateScreenModel.Stage.Failed) {
            Text(
                text = stringResource(MR.strings.update_check_download_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }

        Button(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            enabled = stage != NewUpdateScreenModel.Stage.Downloading,
            onClick = onAcceptUpdate,
        ) {
            Icon(
                imageVector = acceptIcon(stage),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = acceptText(stage, progress))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(16.dp),
                onClick = onRejectUpdate,
            ) {
                Text(text = stringResource(MR.strings.action_not_now))
            }
            OutlinedButton(
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                onClick = onSkipClick,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.UpdateDisabled,
                    contentDescription = stringResource(MR.strings.update_check_skip),
                )
            }
        }
    }
}

@Composable
private fun acceptText(stage: NewUpdateScreenModel.Stage, progress: Int): String = when (stage) {
    NewUpdateScreenModel.Stage.Available -> stringResource(MR.strings.update_check_confirm)
    NewUpdateScreenModel.Stage.Downloading -> stringResource(MR.strings.downloading_with_progress, progress)
    NewUpdateScreenModel.Stage.Downloaded -> stringResource(MR.strings.action_install)
    NewUpdateScreenModel.Stage.Failed -> stringResource(MR.strings.action_retry)
}

private fun acceptIcon(stage: NewUpdateScreenModel.Stage): ImageVector = when (stage) {
    NewUpdateScreenModel.Stage.Available,
    NewUpdateScreenModel.Stage.Downloading,
    -> MaterialSymbols.Rounded.Download
    NewUpdateScreenModel.Stage.Downloaded -> MaterialSymbols.Rounded.Check
    NewUpdateScreenModel.Stage.Failed -> MaterialSymbols.Rounded.Refresh
}

@PreviewLightDark
@Composable
private fun NewUpdateScreenPreview() {
    TachiyomiPreviewTheme {
        NewUpdateScreen(
            versionName = "v0.99.9",
            changelogInfo = """
                ## Yay
                Foobar

                ### More info
                - Hello
                - World
            """.trimIndent(),
            stage = NewUpdateScreenModel.Stage.Available,
            downloadProgress = { 0 },
            onAcceptUpdate = {},
            onRejectUpdate = {},
            onSkipUpdate = {},
        )
    }
}
