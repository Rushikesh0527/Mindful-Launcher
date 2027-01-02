package com.lu4p.fokuslauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lu4p.fokuslauncher.R
import com.lu4p.fokuslauncher.data.model.AppInfo
import com.lu4p.fokuslauncher.data.model.AppShortcutAction
import com.lu4p.fokuslauncher.data.model.ShortcutTarget
import com.lu4p.fokuslauncher.ui.components.LauncherIcon
import com.lu4p.fokuslauncher.ui.components.SearchablePickerDialog
import com.lu4p.fokuslauncher.ui.drawer.groupShortcutActionsIntoProfileSections
import com.lu4p.fokuslauncher.ui.drawer.profileGroupedShortcutItems
import com.lu4p.fokuslauncher.ui.util.clickableWithSystemSound
import com.lu4p.fokuslauncher.utils.containsNormalizedSearch

/**
 * Same action list as home "Edit shortcuts" (open app + launcher / in-app shortcuts), for picking a
 * [com.lu4p.fokuslauncher.data.model.ShortcutTarget].
 */
@Composable
fun ShortcutActionPickerDialog(
    allActions: List<AppShortcutAction>,
    allApps: List<AppInfo>,
    title: String,
    onSelect: (AppShortcutAction) -> Unit,
    onDismiss: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    includeWidgetPageTarget: Boolean = false,
    includePrivateSpaceUnlockTarget: Boolean = false,
    profileDisplayNameOverrides: Map<String, String> = emptyMap(),
) {
    SearchablePickerDialog(
        title = title,
        onDismiss = onDismiss,
        containerColor = containerColor,
    ) { filter, onFilterChange ->
        val context = LocalContext.current
        val appLabel = stringResource(R.string.app_name)
        val widgetPageLabel = stringResource(R.string.widget_page_shortcut_label)
        val rssFeedLabel = stringResource(R.string.rss_feed_shortcut_label)
        val unlockLabel = stringResource(R.string.drawer_private_space_unlock)
        val settingsLabel = stringResource(R.string.settings_title)
        val filtered =
            remember(filter, allActions) {
                val base = allActions.filterNot {
                    it.target is ShortcutTarget.GlobalSearch ||
                        it.target is ShortcutTarget.RssFeed ||
                        it.target is ShortcutTarget.WidgetPage ||
                        it.target is ShortcutTarget.LauncherSettings ||
                        it.target is ShortcutTarget.QuickSettings ||
                        it.target is ShortcutTarget.UnlockPrivateSpace
                }
                if (filter.isBlank()) base
                else base.filter { it.displayLabel.containsNormalizedSearch(filter) }
            }
        val sections =
            remember(filtered, allApps, context, profileDisplayNameOverrides) {
                groupShortcutActionsIntoProfileSections(
                    context,
                    filtered,
                    allApps,
                    profileDisplayNameOverrides,
                )
            }

        OutlinedTextField(
            value = filter,
            onValueChange = onFilterChange,
            label = { Text(stringResource(R.string.search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier =
                Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 420.dp)
        ) {
            if (includeWidgetPageTarget) {
                if (filter.isBlank() || "Global Search".containsNormalizedSearch(filter)) {
                    item(key = "shortcut_action_global_search") {
                        BuiltinShortcutPickerRow(
                            icon = Icons.Default.Search,
                            label = "Global Search",
                            subtitle = "Launcher search, tools & AI",
                            onClick = {
                                onSelect(
                                    AppShortcutAction(
                                        appLabel = appLabel,
                                        actionLabel = "Global Search",
                                        target = ShortcutTarget.GlobalSearch,
                                    )
                                )
                            },
                        )
                    }
                }
                if (filter.isBlank() || rssFeedLabel.containsNormalizedSearch(filter)) {
                    item(key = "shortcut_action_rss_feed") {
                        BuiltinShortcutPickerRow(
                            icon = Icons.Outlined.RssFeed,
                            label = rssFeedLabel,
                            subtitle = "Chronological news reader",
                            onClick = {
                                onSelect(
                                    AppShortcutAction(
                                        appLabel = appLabel,
                                        actionLabel = rssFeedLabel,
                                        target = ShortcutTarget.RssFeed,
                                    )
                                )
                            },
                        )
                    }
                }
                if (filter.isBlank() || widgetPageLabel.containsNormalizedSearch(filter)) {
                    item(key = "shortcut_action_widget_page") {
                        BuiltinShortcutPickerRow(
                            icon = Icons.Outlined.Widgets,
                            label = widgetPageLabel,
                            subtitle = "Side panel with Android widgets",
                            onClick = {
                                onSelect(
                                    AppShortcutAction(
                                        appLabel = appLabel,
                                        actionLabel = widgetPageLabel,
                                        target = ShortcutTarget.WidgetPage,
                                    )
                                )
                            },
                        )
                    }
                }
                if (filter.isBlank() || settingsLabel.containsNormalizedSearch(filter)) {
                    item(key = "shortcut_action_launcher_settings") {
                        BuiltinShortcutPickerRow(
                            icon = Icons.Default.Settings,
                            label = settingsLabel,
                            subtitle = "Mindful Launcher preferences",
                            onClick = {
                                onSelect(
                                    AppShortcutAction(
                                        appLabel = appLabel,
                                        actionLabel = settingsLabel,
                                        target = ShortcutTarget.LauncherSettings,
                                    )
                                )
                            },
                        )
                    }
                }
                if (filter.isBlank() || "Quick Settings".containsNormalizedSearch(filter)) {
                    item(key = "shortcut_action_quick_settings") {
                        BuiltinShortcutPickerRow(
                            icon = Icons.Default.Tune,
                            label = "Quick Settings",
                            subtitle = "Expand system Quick Settings shade",
                            onClick = {
                                onSelect(
                                    AppShortcutAction(
                                        appLabel = appLabel,
                                        actionLabel = "Quick Settings",
                                        target = ShortcutTarget.QuickSettings,
                                    )
                                )
                            },
                        )
                    }
                }
            }

            if (includePrivateSpaceUnlockTarget &&
                (filter.isBlank() || unlockLabel.containsNormalizedSearch(filter))) {
                item(key = "shortcut_action_unlock_private_space") {
                    BuiltinShortcutPickerRow(
                        icon = Icons.Default.LockOpen,
                        label = unlockLabel,
                        subtitle = "Android Private Space",
                        onClick = {
                            onSelect(
                                AppShortcutAction(
                                    appLabel = appLabel,
                                    actionLabel = unlockLabel,
                                    target = ShortcutTarget.UnlockPrivateSpace,
                                )
                            )
                        },
                    )
                }
            }
            profileGroupedShortcutItems(
                sections = sections,
                keyPrefix = "shortcut_action_pick",
                horizontalPadding = 8.dp,
            ) { action ->
                val line =
                    when {
                        action.actionLabel == AppShortcutAction.OPEN_APP_LABEL -> action.appLabel
                        action.target is ShortcutTarget.PhoneDial -> action.appLabel
                        else -> action.displayLabel
                    }
                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickableWithSystemSound { onSelect(action) }
                            .padding(vertical = 8.dp, horizontal = 8.dp)
                ) {
                    val icon = action.icon
                    androidx.compose.foundation.layout.Box(
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                        modifier =
                            Modifier.size(32.dp)
                                .background(
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    androidx.compose.foundation.shape.CircleShape
                                )
                    ) {
                        if (icon != null) {
                            LauncherIcon(
                                drawable = icon,
                                contentDescription = null,
                                iconSize = 26.dp,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        } else {
                            LauncherIcon(
                                imageVector =
                                    if (action.target is ShortcutTarget.PhoneDial) {
                                        Icons.Outlined.Phone
                                    } else {
                                        Icons.AutoMirrored.Filled.Launch
                                    },
                                contentDescription = null,
                                iconSize = 20.dp,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }
    }
}

@Composable
private fun BuiltinShortcutPickerRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier.fillMaxWidth()
                .clickableWithSystemSound(onClick = onClick)
                .padding(vertical = 8.dp, horizontal = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier.size(32.dp)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        CircleShape,
                    ),
        ) {
            LauncherIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        androidx.compose.foundation.layout.Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
