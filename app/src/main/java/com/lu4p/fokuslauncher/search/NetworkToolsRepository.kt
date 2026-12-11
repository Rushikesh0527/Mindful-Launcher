package com.lu4p.fokuslauncher.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkToolsRepository @Inject constructor() {

    private val currencyRegex =
        Regex(
            """^\s*(\d+(?:\.\d+)?)\s*([a-zA-Z]{3})\s+(?:to|in)\s+([a-zA-Z]{3})\s*$""",
            RegexOption.IGNORE_CASE,
        )
    private val defineRegex =
        Regex("""^\s*(?:define|meaning\s+of)\s+([a-zA-Z-]{2,40})\s*$""", RegexOption.IGNORE_CASE)

    private val ratesCache = ConcurrentHashMap<String, Pair<Long, Map<String, Double>>>()

    fun isCurrencyQuery(query: String): Boolean = currencyRegex.matches(query.trim())

    fun isDefineQuery(query: String): Boolean = defineRegex.matches(query.trim())

    suspend fun evaluateCurrency(query: String): InstantToolResult.Currency? =
        withContext(Dispatchers.IO) {
            val match = currencyRegex.matchEntire(query.trim()) ?: return@withContext null
            val amount = match.groupValues[1].toDoubleOrNull() ?: return@withContext null
            val from = match.groupValues[2].uppercase(Locale.ROOT)
            val to = match.groupValues[3].uppercase(Locale.ROOT)
            if (from == to) {
                return@withContext InstantToolResult.Currency(
                    title = "$amount $to",
                    subtitle = "Currency Converter",
                )
            }
            runCatching {
                val rates = fetchRates(from) ?: return@withContext null
                val rate = rates[to] ?: return@withContext null
                val converted =
                    BigDecimal.valueOf(amount * rate)
                        .setScale(2, RoundingMode.HALF_UP)
                        .stripTrailingZeros()
                        .toPlainString()
                InstantToolResult.Currency(
                    title = "$converted $to",
                    subtitle = "$amount $from · Live rate",
                )
            }.getOrNull()
        }

    suspend fun lookupDefinition(query: String): InstantToolResult.Dictionary? =
        withContext(Dispatchers.IO) {
            val match = defineRegex.matchEntire(query.trim()) ?: return@withContext null
            val word = match.groupValues[1].lowercase(Locale.ROOT)
            runCatching {
                val url =
                    URL(
                        "https://api.dictionaryapi.dev/api/v2/entries/en/${
                            URLEncoder.encode(word, "UTF-8")
                        }",
                    )
                val conn =
                    (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                try {
                    if (conn.responseCode !in 200..299) return@withContext null
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(body)
                    val first = arr.optJSONObject(0) ?: return@withContext null
                    val meanings = first.optJSONArray("meanings") ?: return@withContext null
                    val firstMeaning = meanings.optJSONObject(0) ?: return@withContext null
                    val partOfSpeech = firstMeaning.optString("partOfSpeech", "")
                    val defs = firstMeaning.optJSONArray("definitions") ?: return@withContext null
                    val defText =
                        defs.optJSONObject(0)?.optString("definition")?.takeIf { it.isNotBlank() }
                            ?: return@withContext null
                    InstantToolResult.Dictionary(
                        word = first.optString("word", word),
                        partOfSpeech = partOfSpeech,
                        title = defText,
                        subtitle =
                            if (partOfSpeech.isNotBlank()) {
                                "${first.optString("word", word)} ($partOfSpeech)"
                            } else {
                                first.optString("word", word)
                            },
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }

    suspend fun askAi(
        query: String,
        settings: GlobalSearchSettings,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            val apiKey = settings.aiApiKey.trim()
            if (apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Add your AI API key in Settings → Global Search"),
                )
            }
            runCatching {
                when (settings.aiProvider) {
                    AiProviderType.GEMINI -> callGemini(query, apiKey, settings.aiModel)
                    AiProviderType.OPENAI_COMPATIBLE ->
                        callOpenAiCompatible(
                            query = query,
                            apiKey = apiKey,
                            model = settings.aiModel,
                            baseUrl = settings.aiBaseUrl,
                        )
                }
            }
        }

    private fun fetchRates(baseCurrency: String): Map<String, Double>? {
        val now = System.currentTimeMillis()
        ratesCache[baseCurrency]?.let { (ts, cached) ->
            if (now - ts < 30 * 60 * 1000L) return cached
        }
        val url = URL("https://open.er-api.com/v6/latest/${URLEncoder.encode(baseCurrency, "UTF-8")}")
        val conn =
            (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
        try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            if (json.optString("result") != "success") return null
            val ratesObj = json.optJSONObject("rates") ?: return null
            val map = HashMap<String, Double>(ratesObj.length())
            val keys = ratesObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = ratesObj.optDouble(k)
            }
            ratesCache[baseCurrency] = now to map
            return map
        } finally {
            conn.disconnect()
        }
    }

    private fun callGemini(query: String, apiKey: String, model: String): String {
        val cleanModel = model.ifBlank { AiProviderType.GEMINI.defaultModel }
        val url =
            URL(
                "https://generativelanguage.googleapis.com/v1beta/models/${
                    URLEncoder.encode(cleanModel, "UTF-8")
                }:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}",
            )
        val payload =
            JSONObject().apply {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put(
                                "text",
                                "Return a direct, concise plain-text answer in 1-3 short sentences without markdown.",
                            ),
                        ),
                    ),
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", query)),
                        ),
                    ),
                )
            }

        val conn =
            (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("Content-Type", "application/json")
            }
        try {
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val raw = readBody(conn, code)
            if (code !in 200..299) {
                val errMsg =
                    runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }
                        .getOrNull()
                throw IOException(errMsg?.takeIf { it.isNotBlank() } ?: "Gemini error ($code)")
            }
            val root = JSONObject(raw)
            val candidates = root.optJSONArray("candidates") ?: throw IOException("No answer returned")
            val parts =
                candidates.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: throw IOException("Empty AI response")
            val text =
                buildString {
                    for (i in 0 until parts.length()) {
                        val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                        if (t.isNotBlank()) append(t)
                    }
                }.trim()
            if (text.isBlank()) throw IOException("Empty AI response")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun callOpenAiCompatible(
        query: String,
        apiKey: String,
        model: String,
        baseUrl: String,
    ): String {
        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl }
        val cleanModel = model.ifBlank { AiProviderType.OPENAI_COMPATIBLE.defaultModel }
        val url = URL("$cleanBase/chat/completions")
        val payload =
            JSONObject().apply {
                put("model", cleanModel)
                put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "system")
                                .put(
                                    "content",
                                    "Return a direct, concise plain-text answer in 1-3 short sentences without markdown.",
                                ),
                        )
                        .put(JSONObject().put("role", "user").put("content", query)),
                )
            }

        val conn =
            (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
        try {
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val raw = readBody(conn, code)
            if (code !in 200..299) {
                val errMsg =
                    runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }
                        .getOrNull()
                throw IOException(errMsg?.takeIf { it.isNotBlank() } ?: "AI API error ($code)")
            }
            val root = JSONObject(raw)
            val content =
                root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()
            if (content.isBlank()) throw IOException("Empty AI response")
            return content
        } finally {
            conn.disconnect()
        }
    }

    private fun readBody(conn: HttpURLConnection, code: Int): String {
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }
}
