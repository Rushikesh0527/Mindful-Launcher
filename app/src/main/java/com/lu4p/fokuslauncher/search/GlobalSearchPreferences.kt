package com.lu4p.fokuslauncher.search

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.globalSearchDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "global_search_preferences")

@Singleton
class GlobalSearchPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val CONTACTS_ENABLED = booleanPreferencesKey("gs_contacts_enabled")
        val FILES_ENABLED = booleanPreferencesKey("gs_files_enabled")
        val WEBSITES_ENABLED = booleanPreferencesKey("gs_websites_enabled")
        val TOOLS_ENABLED = booleanPreferencesKey("gs_tools_enabled")
        val AI_ENABLED = booleanPreferencesKey("gs_ai_enabled")
        val SETTINGS_SEARCH_ENABLED = booleanPreferencesKey("gs_settings_search_enabled")
        val SHOW_AT_A_GLANCE = booleanPreferencesKey("home_show_at_a_glance")
        val WEB_SEARCH_ENGINE = stringPreferencesKey("gs_web_engine")
        val AI_PROVIDER = stringPreferencesKey("gs_ai_provider")
        val AI_API_KEY = stringPreferencesKey("gs_ai_api_key")
        val AI_MODEL = stringPreferencesKey("gs_ai_model")
        val AI_BASE_URL = stringPreferencesKey("gs_ai_base_url")
    }

    val settingsFlow: Flow<GlobalSearchSettings> =
        context.globalSearchDataStore.data.map { prefs ->
            val providerName = prefs[Keys.AI_PROVIDER] ?: AiProviderType.GEMINI.name
            val provider =
                AiProviderType.entries.firstOrNull { it.name == providerName }
                    ?: AiProviderType.GEMINI
            val engineName = prefs[Keys.WEB_SEARCH_ENGINE] ?: WebSearchEngine.GOOGLE.name
            val engine =
                WebSearchEngine.entries.firstOrNull { it.name == engineName }
                    ?: WebSearchEngine.GOOGLE

            GlobalSearchSettings(
                contactsEnabled = prefs[Keys.CONTACTS_ENABLED] ?: true,
                filesEnabled = prefs[Keys.FILES_ENABLED] ?: true,
                websitesEnabled = prefs[Keys.WEBSITES_ENABLED] ?: true,
                toolsEnabled = prefs[Keys.TOOLS_ENABLED] ?: true,
                aiEnabled = prefs[Keys.AI_ENABLED] ?: true,
                settingsSearchEnabled = prefs[Keys.SETTINGS_SEARCH_ENABLED] ?: true,
                showAtAGlance = prefs[Keys.SHOW_AT_A_GLANCE] ?: false,
                webSearchEngine = engine,
                aiProvider = provider,
                aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
                aiModel = prefs[Keys.AI_MODEL]?.takeIf { it.isNotBlank() } ?: provider.defaultModel,
                aiBaseUrl =
                    prefs[Keys.AI_BASE_URL]?.takeIf { it.isNotBlank() }
                        ?: AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl,
            )
        }

    suspend fun setContactsEnabled(enabled: Boolean) {
        context.globalSearchDataStore.edit { it[Keys.CONTACTS_ENABLED] = enabled }
    }

    suspend fun setFilesEnabled(enabled: Boolean) {
        context.globalSearchDataStore.edit { it[Keys.FILES_ENABLED] = enabled }
    }

    suspend fun setWebsitesEnabled(enabled: Boolean) {
        context.globalSearchDataStore.edit { it[Keys.WEBSITES_ENABLED] = enabled }
    }

    suspend fun setToolsEnabled(enabled: Boolean) {
        context.globalSearchDataStore.edit { it[Keys.TOOLS_ENABLED] = enabled }
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        context.globalSearchDataStore.edit { it[Keys.AI_ENABLED] = enabled }
    }

    suspend fun setSettingsSearchEnabled(enabled: Boolean) {
        context.globalSearchDataStore.edit { it[Keys.SETTINGS_SEARCH_ENABLED] = enabled }
    }

    suspend fun setShowAtAGlance(enabled: Boolean) {
        context.globalSearchDataStore.edit { it[Keys.SHOW_AT_A_GLANCE] = enabled }
    }

    suspend fun setWebSearchEngine(engine: WebSearchEngine) {
        context.globalSearchDataStore.edit { it[Keys.WEB_SEARCH_ENGINE] = engine.name }
    }

    suspend fun setAiProvider(provider: AiProviderType) {
        context.globalSearchDataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER] = provider.name
            prefs[Keys.AI_MODEL] = provider.defaultModel
        }
    }

    suspend fun setAiApiKey(apiKey: String) {
        context.globalSearchDataStore.edit { it[Keys.AI_API_KEY] = apiKey.trim() }
    }

    suspend fun setAiModel(model: String) {
        context.globalSearchDataStore.edit { it[Keys.AI_MODEL] = model.trim() }
    }

    suspend fun setAiBaseUrl(baseUrl: String) {
        context.globalSearchDataStore.edit { it[Keys.AI_BASE_URL] = baseUrl.trim() }
    }
}
