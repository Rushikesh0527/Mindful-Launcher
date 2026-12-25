package com.lu4p.fokuslauncher.ui.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.R
import com.lu4p.fokuslauncher.data.local.noteFolderLabel
import com.lu4p.fokuslauncher.data.local.persistNoteFolderAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.lu4p.fokuslauncher.data.model.HomeExtraWidgetAddType
import com.lu4p.fokuslauncher.data.model.HomeExtraWidgetEntry
import com.lu4p.fokuslauncher.data.model.displayNameForTimeZoneId
import com.lu4p.fokuslauncher.data.model.formatUtcOffsetLabel
import com.lu4p.fokuslauncher.media.MediaNotificationHelper
import com.lu4p.fokuslauncher.ui.components.FokusTextButton
import com.lu4p.fokuslauncher.ui.components.FokusAlertDialog
import com.lu4p.fokuslauncher.ui.home.formatCountdownDateTimeLabel
import com.lu4p.fokuslauncher.ui.settings.components.EditorDragHandleReorderIcon
import com.lu4p.fokuslauncher.ui.settings.components.SettingsDivider
import com.lu4p.fokuslauncher.ui.settings.components.SettingsRow
import com.lu4p.fokuslauncher.ui.settings.components.SettingsToggleRow
import com.lu4p.fokuslauncher.ui.theme.FokusBackdrop
import com.lu4p.fokuslauncher.ui.util.OnResumeEffect
import com.lu4p.fokuslauncher.ui.util.clickableWithSystemSound
import com.lu4p.fokuslauncher.ui.util.rememberLocallyReorderedList
import com.lu4p.fokuslauncher.ui.util.rememberVerticalSlotReorderState
import com.lu4p.fokuslauncher.data.model.WidgetPlacement
import com.lu4p.fokuslauncher.ui.widgets.WidgetHostEventHandler
import com.lu4p.fokuslauncher.ui.widgets.WidgetPageViewModel
import com.lu4p.fokuslauncher.ui.widgets.WidgetProviderPickerDialog
import com.lu4p.fokuslauncher.usage.UsageStatsHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeWidgetsSettingsScreen(
        viewModel: SettingsViewModel = hiltViewModel(),
        globalSearchViewModel: GlobalSearchSettingsViewModel = hiltViewModel(),
        widgetPageViewModel: WidgetPageViewModel = hiltViewModel(),
        onNavigateBack: () -> Unit = {},
        onOpenPomodoroSettings: () -> Unit = {},
        backgroundScrim: Color = FokusBackdrop.ScrimColorWithoutBlur
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val globalSearchState by globalSearchViewModel.uiState.collectAsStateWithLifecycle()
    val widgetPageState by widgetPageViewModel.uiState.collectAsStateWithLifecycle()
    WidgetHostEventHandler(widgetPageViewModel)
    val context = LocalContext.current
    val resources = LocalResources.current
    val noteFolder by viewModel.homeNoteFolderFlow.collectAsStateWithLifecycle(initialValue = "")
    val noteScope = rememberCoroutineScope()
    var noteFolderBusy by remember { mutableStateOf(false) }
    fun saveNoteFolder(folder: String) {
        noteFolderBusy = true
        noteScope.launch {
            try {
                viewModel.setHomeNoteFolder(folder)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(context, R.string.home_note_storage_error, Toast.LENGTH_LONG).show()
            } finally {
                noteFolderBusy = false
            }
        }
    }
    val noteFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.persistNoteFolderAccess(uri)
                saveNoteFolder(uri.toString())
            } catch (_: SecurityException) {
                Toast.makeText(context, R.string.home_note_storage_error, Toast.LENGTH_LONG).show()
            }
        }
    }
    val showAppPickerFor = remember { mutableStateOf<String?>(null) }

    var mediaNotificationAccessTick by remember { mutableIntStateOf(0) }
    var pendingMediaEnable by remember { mutableStateOf(false) }
    var usageAccessTick by remember { mutableIntStateOf(0) }
    var pendingScreenTimeEnable by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    OnResumeEffect(lifecycleOwner) {
        mediaNotificationAccessTick++
        usageAccessTick++
    }
    val mediaNotificationAccessEnabled =
            remember(mediaNotificationAccessTick) {
                MediaNotificationHelper.isListenerEnabled(context)
            }
    val usageAccessEnabled =
            remember(usageAccessTick) { UsageStatsHelper.hasUsageAccess(context) }
    LaunchedEffect(mediaNotificationAccessTick, uiState.showHomeMedia, pendingMediaEnable) {
        if (pendingMediaEnable && mediaNotificationAccessEnabled) {
            pendingMediaEnable = false
            viewModel.setShowHomeMedia(true)
        } else if (uiState.showHomeMedia && !mediaNotificationAccessEnabled) {
            viewModel.setShowHomeMedia(false)
        }
    }
    LaunchedEffect(usageAccessTick, uiState.showHomeScreenTime, pendingScreenTimeEnable) {
        if (pendingScreenTimeEnable && usageAccessEnabled) {
            pendingScreenTimeEnable = false
            viewModel.setShowHomeScreenTime(true)
        } else if (uiState.showHomeScreenTime && !usageAccessEnabled) {
            viewModel.setShowHomeScreenTime(false)
        }
    }

    Column(
            modifier =
                    Modifier.fillMaxSize()
                            .background(backgroundScrim)
                            .navigationBarsPadding()
                            .testTag("home_widgets_settings_screen")
    ) {
        FokusSettingsTopBar(
                titleText = stringResource(R.string.settings_home_widgets),
                onNavigateBack = onNavigateBack,
                containerColor = MaterialTheme.colorScheme.background,
        )

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                SettingsRow(
                        label = stringResource(R.string.add_widget),
                        subtitle =
                                if (widgetPageState.homeWidgets.isEmpty()) {
                                    "Add TickTick or other Android widgets directly to Home"
                                } else {
                                    "${widgetPageState.homeWidgets.size} widget(s) on Home"
                                },
                        onClick = { widgetPageViewModel.openProviderPicker(WidgetPlacement.HOME) },
                )
            }
            items(
                    widgetPageState.homeWidgets,
                    key = { "home_app_widget_${it.id}" },
            ) { hosted ->
                Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                                text = hosted.label.ifBlank { hosted.providerPackageName },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                                text = "${hosted.heightDp}dp",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    FokusTextButton(onClick = { widgetPageViewModel.removeWidget(hosted) }) {
                        Text(stringResource(R.string.settings_remove_other_widget))
                    }
                }
            }
            item { SettingsDivider() }
            items(
                    listOf(
                            Triple(R.string.settings_show_home_clock, uiState.showHomeClock, viewModel::setShowHomeClock),
                            Triple(R.string.settings_show_home_date, uiState.showHomeDate, viewModel::setShowHomeDate),
                    ),
                    key = { it.first },
            ) { (labelRes, checked, onChange) ->
                SettingsToggleRow(
                        label = stringResource(labelRes),
                        checked = checked,
                        onCheckedChange = onChange,
                )
            }
            item {
                HomeDateFormatDropdown(
                        currentStyle = uiState.homeDateFormatStyle,
                        enabled = uiState.showHomeDate,
                        onStyleSelected = viewModel::setHomeDateFormatStyle,
                )
            }
            item {
                SettingsToggleRow(
                        label = stringResource(R.string.settings_show_home_screen_time),
                        subtitle =
                                if (usageAccessEnabled) {
                                    stringResource(R.string.settings_show_home_screen_time_subtitle)
                                } else {
                                    stringResource(
                                            R.string.settings_show_home_screen_time_subtitle_grant_access
                                    )
                                },
                        checked = uiState.showHomeScreenTime,
                        onCheckedChange = { checked ->
                            if (checked) {
                                if (usageAccessEnabled) {
                                    viewModel.setShowHomeScreenTime(true)
                                } else {
                                    pendingScreenTimeEnable = true
                                    UsageStatsHelper.openUsageAccessSettings(context)
                                }
                            } else {
                                pendingScreenTimeEnable = false
                                viewModel.setShowHomeScreenTime(false)
                            }
                        },
                )
            }
            item {
                SettingsToggleRow(
                        label = stringResource(R.string.settings_show_home_note),
                        subtitle = stringResource(R.string.settings_show_home_note_subtitle),
                        checked = uiState.showHomeNote,
                        onCheckedChange = viewModel::setShowHomeNote,
                )
            }
            item {
                ShortcutTargetRow(
                        label = stringResource(R.string.settings_home_note_folder),
                        currentTarget = if (noteFolder.isEmpty()) {
                            stringResource(R.string.settings_home_note_folder_local)
                        } else noteFolderLabel(noteFolder),
                        enabled = uiState.showHomeNote && !noteFolderBusy,
                        onPickApp = {
                            noteFolderPicker.launch(noteFolder.takeIf { it.isNotEmpty() }?.let(Uri::parse))
                        },
                        onClear = { saveNoteFolder("") },
                )
            }
            items(
                    listOf(
                            Triple(R.string.settings_show_home_battery, uiState.showHomeBattery, viewModel::setShowHomeBattery),
                    ),
                    key = { it.first },
            ) { (labelRes, checked, onChange) ->
                SettingsToggleRow(
                        label = stringResource(labelRes),
                        checked = checked,
                        onCheckedChange = onChange,
                )
            }
            item {
                SettingsToggleRow(
                        label = stringResource(R.string.settings_show_home_media),
                        subtitle =
                                if (!mediaNotificationAccessEnabled) {
                                    stringResource(
                                            R.string.settings_show_home_media_subtitle_grant_access
                                    )
                                } else {
                                    stringResource(R.string.settings_show_home_media_subtitle)
                                },
                        checked = uiState.showHomeMedia,
                        onCheckedChange = { checked ->
                            if (checked) {
                                if (mediaNotificationAccessEnabled) {
                                    viewModel.setShowHomeMedia(true)
                                } else {
                                    pendingMediaEnable = true
                                    MediaNotificationHelper.openListenerSettings(context)
                                }
                            } else {
                                pendingMediaEnable = false
                                viewModel.setShowHomeMedia(false)
                            }
                        },
                )
            }
            if (globalSearchState.showAtAGlance) {
                item {
                    SettingsToggleRow(
                            label = "At a Glance",
                            subtitle = "Show quick day & status summary under the date",
                            checked = globalSearchState.showAtAGlance,
                            onCheckedChange = globalSearchViewModel::setShowAtAGlance,
                    )
                }
            }
            item { SettingsDivider() }
            items(
                    listOf(
                            WidgetTapPickerRow(
                                    labelRes = R.string.settings_widget_clock_app,
                                    tapTarget = uiState.preferredClockTap,
                                    pickerKey = "clock",
                                    onClear = { viewModel.setPreferredClockTap(null) },
                            ),
                            WidgetTapPickerRow(
                                    labelRes = R.string.settings_widget_calendar_app,
                                    tapTarget = uiState.preferredCalendarTap,
                                    pickerKey = "calendar",
                                    onClear = { viewModel.setPreferredCalendarTap(null) },
                            ),
                    ),
                    key = { it.labelRes },
            ) { row ->
                ShortcutTargetRow(
                        label = stringResource(row.labelRes),
                        currentTarget =
                                formatWidgetTapTarget(
                                        context = context,
                                        resources = resources,
                                        binding = row.tapTarget,
                                        allApps = uiState.allApps,
                                        allActions = uiState.allShortcutActions,
                                        emptyLabel = row.emptyLabel,
                                ),
                        onPickApp = { showAppPickerFor.value = row.pickerKey },
                        onClear = row.onClear,
                )
            }
        }
    }

    showAppPickerFor.value?.let { pickerTarget ->
        ShortcutActionPickerDialog(
                allActions = uiState.allShortcutActions,
                allApps = uiState.allApps,
                title = stringResource(R.string.edit_shortcuts_section_all_actions),
                onSelect = { action ->
                    when (pickerTarget) {
                        "clock" -> viewModel.setPreferredClockTap(action)
                        "calendar" -> viewModel.setPreferredCalendarTap(action)
                    }
                    showAppPickerFor.value = null
                },
                onDismiss = { showAppPickerFor.value = null },
                profileDisplayNameOverrides = uiState.profileDisplayNameOverrides,
        )
    }

    if (widgetPageState.showProviderPicker) {
        WidgetProviderPickerDialog(
                providers = widgetPageState.providers,
                onSelect = widgetPageViewModel::addProvider,
                onDismiss = widgetPageViewModel::dismissProviderPicker,
        )
    }
}
