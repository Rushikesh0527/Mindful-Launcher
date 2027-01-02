package com.lu4p.fokuslauncher.ui.search

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lu4p.fokuslauncher.data.model.AppInfo
import com.lu4p.fokuslauncher.data.repository.AppRepository
import com.lu4p.fokuslauncher.search.AiAnswerState
import com.lu4p.fokuslauncher.search.ContactsSearchRepository
import com.lu4p.fokuslauncher.search.DeviceSettingItem
import com.lu4p.fokuslauncher.search.DeviceSettingsSearchRepository
import com.lu4p.fokuslauncher.search.FilesSearchRepository
import com.lu4p.fokuslauncher.search.GlobalSearchContact
import com.lu4p.fokuslauncher.search.GlobalSearchFile
import com.lu4p.fokuslauncher.search.GlobalSearchPreferences
import com.lu4p.fokuslauncher.search.GlobalSearchSettings
import com.lu4p.fokuslauncher.search.InstantToolResult
import com.lu4p.fokuslauncher.search.InstantToolsEvaluator
import com.lu4p.fokuslauncher.search.NetworkToolsRepository
import com.lu4p.fokuslauncher.utils.normalizedForSearch
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class GlobalSearchUiState(
    val query: String = "",
    val settings: GlobalSearchSettings = GlobalSearchSettings(),
    val quickApps: List<AppInfo> = emptyList(),
    val matchingApps: List<AppInfo> = emptyList(),
    val matchingContacts: List<GlobalSearchContact> = emptyList(),
    val matchingFiles: List<GlobalSearchFile> = emptyList(),
    val matchingSettings: List<DeviceSettingItem> = emptyList(),
    val instantTool: InstantToolResult? = null,
    val detectedWebsiteUrl: String? = null,
    val aiAnswer: AiAnswerState = AiAnswerState.Idle,
    val hasContactsPermission: Boolean = false,
    val hasFilesPermission: Boolean = false,
    val isWhatsAppInstalled: Boolean = false,
)

@HiltViewModel
class GlobalSearchViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appRepository: AppRepository,
    private val contactsRepo: ContactsSearchRepository,
    private val filesRepo: FilesSearchRepository,
    private val settingsRepo: DeviceSettingsSearchRepository,
    private val networkToolsRepo: NetworkToolsRepository,
    private val preferences: GlobalSearchPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GlobalSearchUiState())
    val uiState: StateFlow<GlobalSearchUiState> = _uiState.asStateFlow()

    private var indexedApps: List<Pair<AppInfo, String>> = emptyList()
    private var searchJob: Job? = null
    private var aiJob: Job? = null

    init {
        refreshPermissions()
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        reloadApps()
    }

    fun refreshPermissions() {
        viewModelScope.launch {
            val contactsPerm = contactsRepo.hasPermission()
            val filesPerm = filesRepo.hasPermission()
            val whatsApp = withContext(Dispatchers.IO) { contactsRepo.isWhatsAppInstalled() }
            _uiState.update {
                it.copy(
                    hasContactsPermission = contactsPerm,
                    hasFilesPermission = filesPerm,
                    isWhatsAppInstalled = whatsApp,
                )
            }
        }
    }

    fun reloadApps() {
        viewModelScope.launch {
            val loaded =
                withContext(Dispatchers.IO) {
                    appRepository.getInstalledApps()
                }
            indexedApps = loaded.map { app ->
                app to app.label.normalizedForSearch()
            }
            val quick = loaded.distinctBy { it.packageName }.take(8)
            _uiState.update { it.copy(quickApps = quick) }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { state ->
            val trimmed = newQuery.trim()
            val nextAiState =
                if (trimmed.isEmpty()) AiAnswerState.Idle else state.aiAnswer
            state.copy(query = newQuery, aiAnswer = nextAiState)
        }
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    matchingApps = emptyList(),
                    matchingContacts = emptyList(),
                    matchingFiles = emptyList(),
                    matchingSettings = emptyList(),
                    instantTool = null,
                    detectedWebsiteUrl = null,
                )
            }
            return
        }

        val settings = _uiState.value.settings
        val normalizedQuery = trimmed.normalizedForSearch()

        val apps =
            indexedApps
                .asSequence()
                .filter { (_, norm) -> norm.contains(normalizedQuery) }
                .sortedBy { (_, norm) -> if (norm.startsWith(normalizedQuery)) 0 else 1 }
                .map { (app, _) -> app }
                .take(8)
                .toList()

        val localTool =
            if (settings.toolsEnabled) InstantToolsEvaluator.evaluate(trimmed) else null
        val websiteUrl =
            if (settings.websitesEnabled) InstantToolsEvaluator.detectWebsiteUrl(trimmed) else null
        val deviceSettings =
            if (settings.settingsSearchEnabled) settingsRepo.search(trimmed) else emptyList()

        _uiState.update {
            it.copy(
                matchingApps = apps,
                matchingSettings = deviceSettings,
                instantTool = localTool,
                detectedWebsiteUrl = websiteUrl,
            )
        }

        searchJob =
            viewModelScope.launch {
                supervisorScope {
                    launch {
                        val contacts =
                            if (settings.contactsEnabled && contactsRepo.hasPermission()) {
                                contactsRepo.searchContacts(trimmed, limit = 6)
                            } else {
                                emptyList()
                            }
                        _uiState.update { it.copy(matchingContacts = contacts) }
                    }
                    launch {
                        if (settings.filesEnabled && filesRepo.hasPermission() && trimmed.length >= 2) {
                            delay(35)
                            val files = filesRepo.searchFiles(trimmed, limit = 8)
                            _uiState.update { it.copy(matchingFiles = files) }
                        } else {
                            _uiState.update { it.copy(matchingFiles = emptyList()) }
                        }
                    }
                    if (settings.toolsEnabled && localTool == null) {
                        val isNetworkTool =
                            networkToolsRepo.isCurrencyQuery(trimmed) ||
                                networkToolsRepo.isDefineQuery(trimmed)
                        if (isNetworkTool) {
                            launch {
                                delay(120)
                                val networkTool =
                                    when {
                                        networkToolsRepo.isCurrencyQuery(trimmed) ->
                                            networkToolsRepo.evaluateCurrency(trimmed)
                                        networkToolsRepo.isDefineQuery(trimmed) ->
                                            networkToolsRepo.lookupDefinition(trimmed)
                                        else -> null
                                    }
                                if (networkTool != null) {
                                    _uiState.update { it.copy(instantTool = networkTool) }
                                }
                            }
                        }
                    }
                }
            }
    }

    fun askAi(queryOverride: String? = null) {
        val query = (queryOverride ?: _uiState.value.query).trim()
        if (query.isBlank()) return
        val settings = _uiState.value.settings
        if (!settings.aiEnabled) return

        aiJob?.cancel()
        _uiState.update { it.copy(aiAnswer = AiAnswerState.Loading(query)) }
        aiJob =
            viewModelScope.launch {
                val result = networkToolsRepo.askAi(query, settings)
                _uiState.update { state ->
                    val nextAi =
                        result.fold(
                            onSuccess = { answer ->
                                AiAnswerState.Success(
                                    query = query,
                                    answer = answer,
                                    providerLabel = settings.aiProvider.displayName,
                                )
                            },
                            onFailure = { err ->
                                AiAnswerState.Error(
                                    query = query,
                                    message = err.message ?: "AI request failed",
                                )
                            },
                        )
                    state.copy(aiAnswer = nextAi)
                }
            }
    }

    fun clearAiAnswer() {
        aiJob?.cancel()
        _uiState.update { it.copy(aiAnswer = AiAnswerState.Idle) }
    }

    fun launchApp(app: AppInfo): Boolean = appRepository.launchApp(app.packageName)

    fun dialContact(number: String) = contactsRepo.dialContact(number)

    fun smsContact(number: String) = contactsRepo.smsContact(number)

    fun openWhatsApp(number: String) = contactsRepo.openWhatsApp(number)

    fun openFile(file: GlobalSearchFile): Boolean = filesRepo.openFile(file)

    fun openSetting(item: DeviceSettingItem): Boolean = settingsRepo.openSetting(item)

    fun openUrl(url: String) {
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        runCatching { context.startActivity(intent) }
    }

    fun searchWeb(query: String) {
        val engine = _uiState.value.settings.webSearchEngine
        val url = engine.urlTemplate.format(Uri.encode(query.trim()))
        openUrl(url)
    }

    fun triggerAlarm(hour: Int, minute: Int) {
        val intent =
            Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        runCatching { context.startActivity(intent) }
    }

    fun triggerTimer(durationSeconds: Int) {
        val intent =
            Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, durationSeconds)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        runCatching { context.startActivity(intent) }
    }

    fun clearQuery() {
        searchJob?.cancel()
        aiJob?.cancel()
        val current = _uiState.value
        if (current.query.isEmpty() &&
            current.matchingApps.isEmpty() &&
            current.matchingContacts.isEmpty() &&
            current.matchingFiles.isEmpty() &&
            current.matchingSettings.isEmpty() &&
            current.instantTool == null &&
            current.detectedWebsiteUrl == null &&
            current.aiAnswer is AiAnswerState.Idle
        ) {
            return
        }
        _uiState.update {
            it.copy(
                query = "",
                matchingApps = emptyList(),
                matchingContacts = emptyList(),
                matchingFiles = emptyList(),
                matchingSettings = emptyList(),
                instantTool = null,
                detectedWebsiteUrl = null,
                aiAnswer = AiAnswerState.Idle,
            )
        }
    }
}
