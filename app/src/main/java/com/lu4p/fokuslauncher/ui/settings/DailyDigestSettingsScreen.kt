package com.lu4p.fokuslauncher.ui.settings

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.rss.DailyDigestPresets
import com.lu4p.fokuslauncher.rss.DigestCategory
import com.lu4p.fokuslauncher.ui.components.FokusAlertDialog
import com.lu4p.fokuslauncher.ui.components.FokusTextButton
import com.lu4p.fokuslauncher.ui.rss.DailyDigestViewModel
import com.lu4p.fokuslauncher.ui.settings.components.SectionHeader
import com.lu4p.fokuslauncher.ui.settings.components.SettingsDivider
import com.lu4p.fokuslauncher.ui.settings.components.SettingsRow
import com.lu4p.fokuslauncher.ui.settings.components.SettingsSwitch
import com.lu4p.fokuslauncher.ui.theme.FokusBackdrop

@Composable
fun DailyDigestSettingsScreen(
    viewModel: DailyDigestViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    backgroundScrim: Color = FokusBackdrop.ScrimColorWithoutBlur,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var expandedId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var addFeedForCategory by remember { mutableStateOf<DigestCategory?>(null) }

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

    val totalStories = uiState.categories.filter { it.enabled }.sumOf { it.count }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundScrim)
            .navigationBarsPadding(),
    ) {
        FokusSettingsTopBar(
            titleText = "Daily Digest Categories",
            onNavigateBack = onNavigateBack,
            containerColor = MaterialTheme.colorScheme.background,
        )

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Today's Digest: $totalStories stories",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            if (uiState.isMutating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pick any categories you want and adjust how many top stories each one shows. Default is 3 Global + 3 India (6 total) with rich summaries.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        )
                    }
                }
            }

            item { SectionHeader("Your Categories (${uiState.categories.size})") }
            item {
                SettingsRow(
                    label = "New custom category",
                    subtitle = "Choose your own name, count, and RSS/website links",
                    onClick = { showCreateDialog = true },
                    trailing = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create category",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
            }

            items(uiState.categories, key = { it.id }) { category ->
                val isExpanded = expandedId == category.id
                DigestCategoryCard(
                    category = category,
                    expanded = isExpanded,
                    onToggleExpand = {
                        expandedId = if (isExpanded) null else category.id
                    },
                    onToggleEnabled = { enabled ->
                        viewModel.toggleCategory(category.id, enabled)
                    },
                    onCountChange = { newCount ->
                        viewModel.setCategoryCount(category.id, newCount)
                    },
                    onAddFeed = { addFeedForCategory = category },
                    onRemoveFeed = { feedId ->
                        viewModel.removeFeedFromCategory(category.id, feedId)
                    },
                    onDeleteCategory = {
                        viewModel.removeCategory(category.id)
                    },
                )
            }

            val existingIds = uiState.categories.map { it.id }.toSet()
            val availablePresets = (DailyDigestPresets.defaults + DailyDigestPresets.extraPresets)
                .filterNot { it.id in existingIds }
            if (availablePresets.isNotEmpty()) {
                item { SettingsDivider() }
                item { SectionHeader("Add Preset Categories") }
                items(availablePresets, key = { "preset_${it.id}" }) { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.addPresetCategory(preset) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = preset.emoji, modifier = Modifier.padding(end = 12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "${preset.feeds.size} sources · ${preset.count} stories",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add ${preset.name}",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item { SettingsDivider() }
            item {
                SettingsRow(
                    label = "Reset to default (3 Global + 3 India)",
                    subtitle = "Restores the original daily-news-digest setup",
                    onClick = viewModel::resetToDefaults,
                )
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }

    if (showCreateDialog) {
        CreateDigestCategoryDialog(
            isLoading = uiState.isMutating,
            onCreate = { name, emoji, count, urls ->
                viewModel.addCustomCategory(name, emoji, count, urls)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    addFeedForCategory?.let { category ->
        AddFeedToCategoryDialog(
            categoryName = category.name,
            isLoading = uiState.isMutating,
            onAdd = { url ->
                viewModel.addFeedToCategory(category.id, url)
                addFeedForCategory = null
            },
            onDismiss = { addFeedForCategory = null },
        )
    }
}

@Composable
private fun DigestCategoryCard(
    category: DigestCategory,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onCountChange: (Int) -> Unit,
    onAddFeed: () -> Unit,
    onRemoveFeed: (String) -> Unit,
    onDeleteCategory: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141418))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = category.emoji, modifier = Modifier.padding(end = 10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${category.count} ${if (category.count == 1) "story" else "stories"} · ${category.feeds.size} sources",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SettingsSwitch(
                checked = category.enabled,
                onCheckedChange = onToggleEnabled,
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            ) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(10.dp))

                // Stories count stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Stories per digest",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { onCountChange((category.count - 1).coerceAtLeast(1)) },
                        enabled = category.count > 1,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = category.count.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    IconButton(
                        onClick = { onCountChange((category.count + 1).coerceAtMost(10)) },
                        enabled = category.count < 10,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase", modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "SOURCES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                category.feeds.forEach { feed ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = feed.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = feed.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onRemoveFeed(feed.id) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove source",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FokusTextButton(onClick = onAddFeed) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add source")
                    }
                    FokusTextButton(onClick = onDeleteCategory) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateDigestCategoryDialog(
    isLoading: Boolean,
    onCreate: (name: String, emoji: String, count: Int, feedUrls: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📰") }
    var count by remember { mutableIntStateOf(3) }
    var urlsText by remember { mutableStateOf("") }

    FokusAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Digest Category", color = MaterialTheme.colorScheme.onBackground) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { emoji = it.take(2) },
                        label = { Text("Icon") },
                        singleLine = true,
                        modifier = Modifier.width(68.dp),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Category name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Top stories:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { count = (count - 1).coerceAtLeast(1) }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                    }
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    IconButton(onClick = { count = (count + 1).coerceAtMost(10) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase")
                    }
                }
                OutlinedTextField(
                    value = urlsText,
                    onValueChange = { urlsText = it },
                    label = { Text("RSS or website URLs (one per line)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            FokusTextButton(
                enabled = name.isNotBlank() && urlsText.isNotBlank() && !isLoading,
                onClick = {
                    val urls = urlsText.lines().map { it.trim() }.filter { it.isNotBlank() }
                    onCreate(name, emoji, count, urls)
                },
            ) {
                Text(if (isLoading) "Adding..." else "Create")
            }
        },
        dismissButton = {
            FokusTextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AddFeedToCategoryDialog(
    categoryName: String,
    isLoading: Boolean,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var url by remember { mutableStateOf("") }
    FokusAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add source to $categoryName", color = MaterialTheme.colorScheme.onBackground) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("https://example.com/rss.xml") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            FokusTextButton(
                enabled = url.isNotBlank() && !isLoading,
                onClick = { onAdd(url) },
            ) {
                Text(if (isLoading) "Adding..." else "Add")
            }
        },
        dismissButton = {
            FokusTextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
