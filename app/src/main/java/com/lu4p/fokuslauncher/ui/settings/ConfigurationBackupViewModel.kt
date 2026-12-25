package com.lu4p.fokuslauncher.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lu4p.fokuslauncher.R
import com.lu4p.fokuslauncher.data.backup.ConfigurationBackup
import com.lu4p.fokuslauncher.data.local.ConfigurationExportDestination
import com.lu4p.fokuslauncher.data.local.PreferencesManager
import com.lu4p.fokuslauncher.data.repository.AppRepository
import com.lu4p.fokuslauncher.data.util.AppLocaleHelper
import com.lu4p.fokuslauncher.utils.WallpaperHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ConfigurationBackupViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val backup: ConfigurationBackup,
    private val appRepository: AppRepository,
    private val preferencesManager: PreferencesManager,
) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _pending = MutableStateFlow<ConfigurationBackup.Snapshot?>(null)
    val pending = _pending.asStateFlow()
    private val _message = MutableStateFlow<Int?>(null)
    val message = _message.asStateFlow()
    val exportDestination = preferencesManager.configurationExportDestinationFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        ConfigurationExportDestination.FILE_MANAGER,
    )

    fun clearMessage() { _message.value = null }
    fun cancelImport() { _pending.value = null }

    fun setExportDestination(destination: ConfigurationExportDestination) {
        viewModelScope.launch {
            preferencesManager.setConfigurationExportDestination(destination)
        }
    }

    fun exportTo(uri: Uri) = operation(R.string.configuration_export_success) {
        val text = backup.export()
        context.contentResolver.openOutputStream(uri, "wt")?.use {
            it.write(text.toByteArray(Charsets.UTF_8))
        } ?: error("Cannot open destination")
    }

    fun exportToGoogleDrive(onLaunchIntent: (Intent) -> Unit) = operation(null) {
        val text = backup.export()
        val dir = File(context.cacheDir, "backup_export").apply { mkdirs() }
        val file = File(dir, "mindful-launcher-configuration.json")
        file.writeText(text, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val driveIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "mindful-launcher-configuration.json")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage(GOOGLE_DRIVE_PACKAGE)
        }
        val launchIntent =
            if (context.packageManager.resolveActivity(driveIntent, 0) != null) {
                driveIntent
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "mindful-launcher-configuration.json")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                Intent.createChooser(
                    shareIntent,
                    context.getString(R.string.configuration_export_google_drive),
                )
            }
        withContext(Dispatchers.Main) {
            onLaunchIntent(launchIntent)
        }
    }

    private companion object {
        const val GOOGLE_DRIVE_PACKAGE = "com.google.android.apps.docs"
    }

    fun prepareImport(uri: Uri) = operation(null) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= ConfigurationBackup.MAX_BYTES)
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: error("Cannot open backup")
        require(bytes.size <= ConfigurationBackup.MAX_BYTES)
        _pending.value = backup.parse(bytes.toString(Charsets.UTF_8))
    }

    fun confirmImport() {
        val snapshot = _pending.value ?: return
        _pending.value = null
        operation(R.string.configuration_import_success) {
            backup.restore(snapshot)
            appRepository.invalidateCache()
            withContext(Dispatchers.Main) { AppLocaleHelper.applyLocaleTag(snapshot.localeTag) }
            if (!snapshot.usesPhotoWallpaper) WallpaperHelper.setBlackWallpaper(context)
        }
    }

    private fun operation(success: Int?, action: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                action()
                _message.value = success
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _pending.value = null
                _message.value = R.string.configuration_backup_failed
            } finally {
                _busy.value = false
            }
        }
    }
}
