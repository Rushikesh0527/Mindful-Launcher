package com.lu4p.fokuslauncher.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.R
import com.lu4p.fokuslauncher.rss.RssFeedSource
import com.lu4p.fokuslauncher.rss.RssPresetFeeds
import com.lu4p.fokuslauncher.ui.components.FokusAlertDialog
import com.lu4p.fokuslauncher.ui.components.FokusTextButton
import com.lu4p.fokuslauncher.ui.rss.AddRssFeedDialog
import com.lu4p.fokuslauncher.ui.rss.RssFeedViewModel
import com.lu4p.fokuslauncher.ui.settings.components.SectionHeader
import com.lu4p.fokuslauncher.ui.settings.components.SettingsDivider
import com.lu4p.fokuslauncher.ui.settings.components.SettingsRow
import com.lu4p.fokuslauncher.ui.settings.components.SettingsSwitch
import com.lu4p.fokuslauncher.ui.settings.components.SettingsToggleRow
import com.lu4p.fokuslauncher.ui.settings.components.SubpageChevron
import com.lu4p.fokuslauncher.ui.theme.FokusBackdrop
import kotlinx.coroutines.launch

@Composable
fun RssSettingsScreen(
    viewModel: RssFeedViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onOpenGesturesSettings: () -> Unit = {},
    onOpenRssFeed: () -> Unit = {},
    onOpenDailyDigestSettings: () -> Unit = {},
    backgroundScrim: Color = FokusBackdrop.ScrimColorWithoutBlur,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<RssFeedSource?>(null) }

    val importOpmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { xml ->
                if (!xml.isNullOrBlank()) {
                    viewModel.importOpml(xml)
                } else {
                    Toast.makeText(context, "OPML file is empty", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                Toast.makeText(context, "Could not read file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportOpmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/xml"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val opml = viewModel.exportOpml()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(opml)
                    }
                }.onSuccess {
                    Toast.makeText(context, "Exported OPML", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Could not save OPML", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.statusMessage) {
        uiState.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
        uiState.statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(backgroundScrim)
                .navigationBarsPadding(),
    ) {
        FokusSettingsTopBar(
            titleText = stringResource(R.string.rss_feed_settings_title),
            onNavigateBack = onNavigateBack,
            containerColor = MaterialTheme.colorScheme.background,
        )

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Activate with a Gesture",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Open Settings → Gestures and pick \"RSS Feed\" for Swipe Left, Swipe Right, or any Two-Finger Swipe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            item {
                SettingsRow(
                    label = "Open RSS Feed",
                    subtitle = "View your subscribed articles now",
                    onClick = onOpenRssFeed,
                    trailing = { SubpageChevron() },
                )
            }
            item {
                SettingsRow(
                    label = "Daily Digest categories",
                    subtitle = "Choose categories & story counts (default: 3 Global + 3 India)",
                    onClick = onOpenDailyDigestSettings,
                    trailing = { SubpageChevron() },
                )
            }
            item {
                SettingsRow(
                    label = "Assign to a gesture",
                    subtitle = "Choose Swipe Left, Swipe Right, or Two-Finger Swipe",
                    onClick = onOpenGesturesSettings,
                    trailing = { SubpageChevron() },
                )
            }

            item { SettingsDivider() }
            item { SectionHeader("Reading & Display") }
            item {
                SettingsToggleRow(
                    label = "Show article images",
                    subtitle = "Display hero banners and thumbnails when feeds provide them",
                    checked = uiState.settings.showImages,
                    onCheckedChange = viewModel::setShowImages,
                )
            }
            item {
                SettingsToggleRow(
                    label = "Show article summaries",
                    subtitle = "Display short plain-text excerpts under headlines",
                    checked = uiState.settings.showSummaries,
                    onCheckedChange = viewModel::setShowSummaries,
                )
            }
            item {
                SettingsToggleRow(
                    label = "Hide read articles",
                    subtitle = "Show only unread items in your main feed",
                    checked = uiState.settings.hideReadArticles,
                    onCheckedChange = viewModel::setHideReadArticles,
                )
            }
            item {
                SettingsToggleRow(
                    label = "Reader preview sheet",
                    subtitle = "Show a clean summary sheet before opening the browser",
                    checked = uiState.settings.openInReaderPreview,
                    onCheckedChange = viewModel::setOpenInReaderPreview,
                )
            }

            item { SettingsDivider() }
            item { SectionHeader("Subscriptions (${uiState.settings.feeds.size})") }
            item {
                SettingsRow(
                    label = "Add RSS or Website URL",
                    subtitle = "Auto-discovers RSS and Atom feeds",
                    onClick = { showAddDialog = true },
                    trailing = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add feed",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
            }

            items(uiState.settings.feeds, key = { it.id }) { feed ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = feed.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = feed.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { renameTarget = feed }) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Rename feed",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { viewModel.removeFeed(feed) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Remove feed",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    SettingsSwitch(
                        checked = feed.enabled,
                        onCheckedChange = { checked -> viewModel.toggleFeedEnabled(feed, checked) },
                    )
                }
            }

            val subscribedUrls = uiState.settings.feeds.map { it.url.lowercase() }.toSet()
            val availablePresets = RssPresetFeeds.suggested.filterNot {
                it.url.lowercase() in subscribedUrls
            }
            if (availablePresets.isNotEmpty()) {
                item { SettingsDivider() }
                item { SectionHeader("Quick Add Suggested Feeds") }
                items(availablePresets, key = { it.url }) { preset ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !uiState.isAddingFeed) {
                                    viewModel.addPreset(preset)
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = preset.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add ${preset.title}",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item { SettingsDivider() }
            item { SectionHeader("OPML & Data") }
            item {
                SettingsRow(
                    label = "Import OPML",
                    subtitle = "Import feed subscriptions from another RSS reader",
                    onClick = { importOpmlLauncher.launch(arrayOf("*/*")) },
                )
            }
            item {
                SettingsRow(
                    label = "Export OPML",
                    subtitle = "Save your subscribed feeds as mindful-feeds.opml",
                    onClick = { exportOpmlLauncher.launch("mindful-feeds.opml") },
                )
            }
            item {
                SettingsRow(
                    label = "Clear read history",
                    subtitle = "Mark all cached articles as unread",
                    onClick = viewModel::clearReadHistory,
                )
            }
            item {
                SettingsRow(
                    label = "Clear cached articles",
                    subtitle = "Remove offline article cache",
                    onClick = viewModel::clearCache,
                )
            }
        }
    }

    if (showAddDialog) {
        AddRssFeedDialog(
            isLoading = uiState.isAddingFeed,
            onAdd = { url ->
                viewModel.addFeed(url)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    renameTarget?.let { feed ->
        var draft by remember(feed.id) { mutableStateOf(feed.title) }
        FokusAlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename feed", color = MaterialTheme.colorScheme.onBackground) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                FokusTextButton(
                    onClick = {
                        viewModel.renameFeed(feed, draft)
                        renameTarget = null
                    },
                    enabled = draft.isNotBlank(),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                FokusTextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}
