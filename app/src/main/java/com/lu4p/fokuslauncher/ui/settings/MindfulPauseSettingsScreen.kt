package com.lu4p.fokuslauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.data.model.AppInfo
import com.lu4p.fokuslauncher.data.repository.AppRepository
import com.lu4p.fokuslauncher.search.MindfulPauseConfig
import com.lu4p.fokuslauncher.search.MindfulPauseManager
import com.lu4p.fokuslauncher.search.MindfulPauseRequest
import com.lu4p.fokuslauncher.ui.settings.components.SectionHeader
import com.lu4p.fokuslauncher.ui.settings.components.SettingsDivider
import com.lu4p.fokuslauncher.ui.settings.components.SettingsToggleRow
import com.lu4p.fokuslauncher.ui.theme.FokusBackdrop
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class MindfulPauseSettingsViewModel @Inject constructor(
    private val mindfulPauseManager: MindfulPauseManager,
    private val appRepository: AppRepository,
) : ViewModel() {
    val config: StateFlow<MindfulPauseConfig> = mindfulPauseManager.configFlow
    val activeRequest: StateFlow<MindfulPauseRequest?> = mindfulPauseManager.activeRequest

    fun launchOrPause(packageName: String, appLabel: String, onProceed: () -> Unit) =
        mindfulPauseManager.launchOrPause(packageName, appLabel, onProceed)

    fun dismissPause() = mindfulPauseManager.dismiss()
    fun proceedPause() = mindfulPauseManager.proceed()

    suspend fun loadApps(): List<AppInfo> =
        withContext(Dispatchers.IO) {
            appRepository.getInstalledApps()
                .filter { it.launcherShortcutId == null }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }

    fun setEnabled(enabled: Boolean) = mindfulPauseManager.setEnabled(enabled)
    fun setDurationSeconds(seconds: Int) = mindfulPauseManager.setDurationSeconds(seconds)
    fun togglePackage(packageName: String) = mindfulPauseManager.togglePackage(packageName)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MindfulPauseSettingsScreen(
    viewModel: MindfulPauseSettingsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    backgroundScrim: Color = FokusBackdrop.ScrimColorWithoutBlur,
) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = viewModel.loadApps()
    }

    val filteredApps =
        remember(apps, search, config.pausedPackages) {
            val q = search.trim().lowercase()
            val list =
                if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) }
            list.sortedByDescending { it.packageName in config.pausedPackages }
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(backgroundScrim)
                .navigationBarsPadding(),
    ) {
        FokusSettingsTopBar(
            titleText = "Mindful Pause",
            onNavigateBack = onNavigateBack,
            containerColor = MaterialTheme.colorScheme.background,
        )

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                SettingsToggleRow(
                    label = "Enable Mindful Pause",
                    subtitle = "Pause and breathe before opening selected distracting apps",
                    checked = config.enabled,
                    onCheckedChange = viewModel::setEnabled,
                )
            }

            item { SectionHeader("Pause Duration") }
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(3, 5, 10, 15, 20, 30).forEach { sec ->
                        FilterChip(
                            selected = config.durationSeconds == sec,
                            onClick = { viewModel.setDurationSeconds(sec) },
                            label = { Text("${sec}s") },
                        )
                    }
                }
            }

            item { SettingsDivider() }
            item { SectionHeader("Distracting Apps (${config.pausedPackages.size} selected)") }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter apps…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }

            items(
                items = filteredApps,
                key = { it.packageName },
            ) { app ->
                val checked = app.packageName in config.pausedPackages
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.togglePackage(app.packageName) }
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { viewModel.togglePackage(app.packageName) },
                    )
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}
