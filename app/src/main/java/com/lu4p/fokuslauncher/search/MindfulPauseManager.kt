package com.lu4p.fokuslauncher.search

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private val Context.mindfulPauseDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "mindful_pause_preferences")

data class MindfulPauseConfig(
    val enabled: Boolean = true,
    val durationSeconds: Int = 5,
    val pausedPackages: Set<String> = emptySet(),
)

data class MindfulPauseRequest(
    val packageName: String,
    val appLabel: String,
    val durationSeconds: Int,
    val onProceed: () -> Unit,
)

@Singleton
class MindfulPauseManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val ENABLED = booleanPreferencesKey("mp_enabled")
        val DURATION_SECONDS = intPreferencesKey("mp_duration_seconds")
        val PAUSED_PACKAGES = stringSetPreferencesKey("mp_paused_packages")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val configFlow: StateFlow<MindfulPauseConfig> =
        context.mindfulPauseDataStore.data
            .map { prefs ->
                MindfulPauseConfig(
                    enabled = prefs[Keys.ENABLED] ?: true,
                    durationSeconds = (prefs[Keys.DURATION_SECONDS] ?: 5).coerceIn(3, 60),
                    pausedPackages = prefs[Keys.PAUSED_PACKAGES] ?: emptySet(),
                )
            }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = MindfulPauseConfig(),
            )

    private val _activeRequest = MutableStateFlow<MindfulPauseRequest?>(null)
    val activeRequest: StateFlow<MindfulPauseRequest?> = _activeRequest.asStateFlow()

    @Volatile
    private var bypassedPackage: String? = null

    init {
        instance = this
    }

    companion object {
        @Volatile
        var instance: MindfulPauseManager? = null
            private set
    }

    fun launchOrPause(
        packageName: String,
        appLabel: String,
        onProceed: () -> Unit,
    ) {
        if (bypassedPackage == packageName) {
            onProceed()
            return
        }
        val cfg = configFlow.value
        if (cfg.enabled && packageName in cfg.pausedPackages) {
            _activeRequest.value =
                MindfulPauseRequest(
                    packageName = packageName,
                    appLabel = appLabel,
                    durationSeconds = cfg.durationSeconds,
                    onProceed = onProceed,
                )
        } else {
            onProceed()
        }
    }

    fun dismiss() {
        _activeRequest.value = null
    }

    fun proceed() {
        val req = _activeRequest.value ?: return
        _activeRequest.value = null
        bypassedPackage = req.packageName
        try {
            req.onProceed()
        } finally {
            bypassedPackage = null
        }
    }

    fun setEnabled(enabled: Boolean) {
        scope.launch {
            context.mindfulPauseDataStore.edit { it[Keys.ENABLED] = enabled }
        }
    }

    fun setDurationSeconds(seconds: Int) {
        scope.launch {
            context.mindfulPauseDataStore.edit {
                it[Keys.DURATION_SECONDS] = seconds.coerceIn(3, 60)
            }
        }
    }

    fun togglePackage(packageName: String) {
        scope.launch {
            context.mindfulPauseDataStore.edit { prefs ->
                val current = prefs[Keys.PAUSED_PACKAGES] ?: emptySet()
                prefs[Keys.PAUSED_PACKAGES] =
                    if (packageName in current) current - packageName else current + packageName
            }
        }
    }
}
