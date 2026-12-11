package com.lu4p.fokuslauncher.search

import android.net.Uri

enum class AiProviderType(val displayName: String, val defaultModel: String, val defaultBaseUrl: String) {
    GEMINI(
        displayName = "Google Gemini",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
    ),
    OPENAI_COMPATIBLE(
        displayName = "OpenAI / Compatible",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1",
    ),
}

enum class WebSearchEngine(val displayName: String, val urlTemplate: String) {
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    PERPLEXITY("Perplexity", "https://www.perplexity.ai/search?q=%s"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s"),
    YOUTUBE("YouTube", "https://www.youtube.com/results?search_query=%s"),
}

data class GlobalSearchSettings(
    val contactsEnabled: Boolean = true,
    val filesEnabled: Boolean = true,
    val websitesEnabled: Boolean = true,
    val toolsEnabled: Boolean = true,
    val aiEnabled: Boolean = true,
    val settingsSearchEnabled: Boolean = true,
    val showAtAGlance: Boolean = false,
    val webSearchEngine: WebSearchEngine = WebSearchEngine.GOOGLE,
    val aiProvider: AiProviderType = AiProviderType.GEMINI,
    val aiApiKey: String = "",
    val aiModel: String = AiProviderType.GEMINI.defaultModel,
    val aiBaseUrl: String = AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl,
)

data class GlobalSearchContact(
    val contactId: Long,
    val displayName: String,
    val primaryNumber: String,
    val allNumbers: List<String>,
    val photoUri: String? = null,
)

data class GlobalSearchFile(
    val id: Long,
    val name: String,
    val mimeType: String?,
    val relativePath: String?,
    val uri: Uri,
    val dateModifiedSeconds: Long,
)

sealed interface InstantToolResult {
    val title: String
    val subtitle: String
    val copyValue: String

    data class Calculator(
        val expression: String,
        override val title: String,
        override val subtitle: String = "Calculator",
    ) : InstantToolResult {
        override val copyValue: String get() = title
    }

    data class UnitConversion(
        override val title: String,
        override val subtitle: String,
    ) : InstantToolResult {
        override val copyValue: String get() = title
    }

    data class ColorPreview(
        val argb: Int,
        override val title: String,
        override val subtitle: String,
    ) : InstantToolResult {
        override val copyValue: String get() = title
    }

    data class DateTime(
        override val title: String,
        override val subtitle: String,
    ) : InstantToolResult {
        override val copyValue: String get() = title
    }

    data class AlarmAction(
        val hour: Int,
        val minute: Int,
        override val title: String,
        override val subtitle: String = "Tap to set alarm",
    ) : InstantToolResult {
        override val copyValue: String get() = title
    }

    data class TimerAction(
        val durationSeconds: Int,
        override val title: String,
        override val subtitle: String = "Tap to start timer",
    ) : InstantToolResult {
        override val copyValue: String get() = title
    }

    data class Currency(
        override val title: String,
        override val subtitle: String,
    ) : InstantToolResult {
        override val copyValue: String get() = title
    }

    data class Dictionary(
        val word: String,
        val partOfSpeech: String,
        override val title: String,
        override val subtitle: String,
    ) : InstantToolResult {
        override val copyValue: String get() = "$word: $title"
    }
}

sealed interface AiAnswerState {
    data object Idle : AiAnswerState
    data class Loading(val query: String) : AiAnswerState
    data class Success(val query: String, val answer: String, val providerLabel: String) : AiAnswerState
    data class Error(val query: String, val message: String) : AiAnswerState
}
