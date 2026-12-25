package com.lu4p.fokuslauncher.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.R
import com.lu4p.fokuslauncher.data.local.ConfigurationExportDestination
import com.lu4p.fokuslauncher.ui.components.FokusAlertDialog
import com.lu4p.fokuslauncher.ui.components.FokusTextButton
import com.lu4p.fokuslauncher.ui.settings.components.SettingsRow

@Composable
fun ConfigurationBackupRow(viewModel: ConfigurationBackupViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val exportDestination by viewModel.exportDestination.collectAsStateWithLifecycle()
    var showActions by rememberSaveable { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        if (it != null) viewModel.exportTo(it)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) viewModel.prepareImport(it)
    }
    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearMessage()
        }
    }
    SettingsRow(
        label = stringResource(R.string.configuration_backup_title),
        subtitle = stringResource(if (busy) R.string.configuration_backup_busy else R.string.configuration_backup_subtitle),
        verticalPadding = 14.dp,
        onClick = { if (!busy) showActions = true },
    )
    if (showActions) {
        FokusAlertDialog(
            onDismissRequest = { showActions = false },
            title = { Text(stringResource(R.string.configuration_backup_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.configuration_backup_details))
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.configuration_export_destination_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                    ExportDestinationOptionRow(
                        label = stringResource(R.string.configuration_export_file_manager),
                        subtitle = stringResource(R.string.configuration_export_file_manager_subtitle),
                        selected = exportDestination == ConfigurationExportDestination.FILE_MANAGER,
                        onClick = {
                            viewModel.setExportDestination(ConfigurationExportDestination.FILE_MANAGER)
                        },
                    )
                    ExportDestinationOptionRow(
                        label = stringResource(R.string.configuration_export_google_drive),
                        subtitle = stringResource(R.string.configuration_export_google_drive_subtitle),
                        selected = exportDestination == ConfigurationExportDestination.GOOGLE_DRIVE,
                        onClick = {
                            viewModel.setExportDestination(ConfigurationExportDestination.GOOGLE_DRIVE)
                        },
                    )
                }
            },
            confirmButton = {
                Column {
                    FokusTextButton(onClick = {
                        showActions = false
                        when (exportDestination) {
                            ConfigurationExportDestination.FILE_MANAGER ->
                                export.launch("mindful-launcher-configuration.json")
                            ConfigurationExportDestination.GOOGLE_DRIVE ->
                                viewModel.exportToGoogleDrive { intent ->
                                    runCatching { context.startActivity(intent) }
                                }
                        }
                    }) { Text(stringResource(R.string.configuration_export)) }
                    FokusTextButton(onClick = {
                        showActions = false
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    }) { Text(stringResource(R.string.configuration_import)) }
                }
            },
            dismissButton = {
                FokusTextButton(onClick = { showActions = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (pending != null) {
        FokusAlertDialog(
            onDismissRequest = viewModel::cancelImport,
            title = { Text(stringResource(R.string.configuration_import)) },
            text = { Text(stringResource(R.string.configuration_import_confirm)) },
            confirmButton = {
                FokusTextButton(onClick = viewModel::confirmImport) { Text(stringResource(R.string.configuration_import)) }
            },
            dismissButton = {
                FokusTextButton(onClick = viewModel::cancelImport) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun ExportDestinationOptionRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
