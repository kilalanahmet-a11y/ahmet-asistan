package com.credentials.assistant.by.ahmet

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.regex.Pattern

object AssistantEngine {

    fun fetchHtml(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
            setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9,en;q=0.8")
        }
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    fun extractFirstChannelPath(html: String): String? {
        val handleMatcher = Pattern.compile("\"canonicalBaseUrl\":\"(/@[A-Za-z0-9._-]+)\"").matcher(html)
        if (handleMatcher.find()) return handleMatcher.group(1)
        val channelMatcher = Pattern.compile("\"canonicalBaseUrl\":\"(/channel/UC[A-Za-z0-9_-]+)\"").matcher(html)
        if (channelMatcher.find()) return channelMatcher.group(1)
        return null
    }

    fun extractFirstVideoId(html: String): String? {
        val matcher = Pattern.compile("\"videoId\":\"([A-Za-z0-9_-]{11})\"").matcher(html)
        return if (matcher.find()) matcher.group(1) else null
    }

    fun selectModelsForPrompt(selectedMode: String, prompt: String): List<String> {
        if (selectedMode != "Auto") {
            return listOf(selectedMode, "gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite").distinct()
        }
        val lower = prompt.lowercase(Locale("tr", "TR"))
        val isComplex = prompt.length > 140 || lower.contains("nedir") || lower.contains("neden") ||
            lower.contains("açıkla") || lower.contains("karşılaştır") || lower.contains("kod") ||
            lower.contains("islam") || lower.contains("dini") || lower.contains("ayet") || lower.contains("hadis")
        return if (isComplex) {
            listOf("gemini-4-neon", "gemini-4-carbon", "gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite")
        } else {
            listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-3.6-flash")
        }
    }

    fun executeGeminiRequest(userKey: String, model: String, history: List<Pair<String, String>>, prompt: String): String? {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 25000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", userKey)
        }
        val contentsArray = JSONArray()
        for ((role, text) in history) {
            contentsArray.put(JSONObject().put("role", role).put("parts", JSONArray().put(JSONObject().put("text", text))))
        }
        contentsArray.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt))))

        val sys = JSONObject().put("parts", JSONArray().put(JSONObject().put("text",
            "Sen Türkçe konuşan, klasik Google Asistan gibi net ve hızlı yanıt veren hem de akıllı sohbet edebilen kişisel asistansın. Dini veya genel sorularda güvenilir kaynaklara atıf yaparak özet sun ve uygunsa kısa devam önerileri ekle."
        )))
        val bodyJson = JSONObject().put("systemInstruction", sys).put("contents", contentsArray)
        OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(bodyJson.toString()); it.flush() }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val responseBody = BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
        if (code !in 200..299) throw RuntimeException("HTTP $code")

        val json = JSONObject(responseBody)
        val candidates = json.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return null
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val t = parts.getJSONObject(i).optString("text", "")
            if (t.isNotEmpty()) sb.append(t)
        }
        return sb.toString()
    }
}
