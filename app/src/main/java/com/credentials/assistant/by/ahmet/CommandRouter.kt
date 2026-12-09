package com.credentials.assistant.by.ahmet

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.provider.AlarmClock
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.regex.Pattern

object CommandRouter {
    private fun ytUrl(path: String, query: String? = null, sp: String? = null): String {
        val b = Uri.Builder().scheme("https").authority("www.youtube.com").appendEncodedPath(path)
        if (query != null) b.appendQueryParameter("search_query", query)
        if (sp != null) b.appendQueryParameter("sp", sp)
        return b.build().toString()
    }

    private fun googleSearchUrl(q: String): String =
        Uri.Builder().scheme("https").authority("www.google.com").appendPath("search").appendQueryParameter("q", q).build().toString()

    fun openUrl(ctx: Context, u: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } }

    fun openYt(ctx: Context, id: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$id"))) }
            .onFailure {
                val u = Uri.Builder().scheme("https").authority("www.youtube.com").appendPath("watch").appendQueryParameter("v", id).build().toString()
                openUrl(ctx, u)
            }
    }

    fun tryClassic(ctx: Context, raw: String, ex: ExecutorService, mh: Handler, add: (String, String?, ChatAction?) -> Int, upd: (Int, String, String?, ChatAction?) -> Unit): Boolean {
        val low = raw.lowercase(Locale("tr", "TR")).trim()
        if (low.contains("youtube") || low.contains("kanal") || low.contains("videosu") || low.contains("videolarından")) {
            handleYt(ctx, raw, ex, mh, add, upd); return true
        }
        if (low.contains("alarm")) {
            val m = Pattern.compile("(\\d{1,2})[:.](\\d{2})").matcher(low)
            if (m.find()) {
                val h = m.group(1)?.toIntOrNull() ?: 8; val min = m.group(2)?.toIntOrNull() ?: 0
                runCatching { ctx.startActivity(Intent(AlarmClock.ACTION_SET_ALARM).apply { putExtra(AlarmClock.EXTRA_HOUR, h.coerceIn(0, 23)); putExtra(AlarmClock.EXTRA_MINUTES, min.coerceIn(0, 59)) }) }
                    .onSuccess { add(String.format(Locale.US, "Tamam, %02d:%02d için alarm kuruyorum.", h, min), "Klasik Asistan • Alarm", null) }
                return true
            }
        }
        if (low.startsWith("web'de ara ") || low.startsWith("google'da ara ")) {
            val q = raw.replaceFirst(Regex("(?i)^(web'de ara|google'da ara)\\s*"), "").trim()
            val u = googleSearchUrl(q)
            openUrl(ctx, u); add("Web'de \"$q\" sonuçlarını açtım.", "Web Arama", ChatAction("Tekrar Aç", u)); return true
        }
        if ((low.endsWith(" aç") || low.endsWith(" aç.")) && !low.contains("kanal") && !low.contains("video")) {
            val t = low.replace(Regex("(uygulamasını|['’]ı|['’]i|['’]u|['’]ü)?\\s*aç\\.?$"), "").trim()
            val pm = ctx.packageManager
            for (info in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }, PackageManager.MATCH_ALL)) {
                if (info.loadLabel(pm).toString().lowercase(Locale("tr", "TR")).contains(t)) {
                    pm.getLaunchIntentForPackage(info.activityInfo.packageName)?.let { ctx.startActivity(it); add("Tamam, $t açılıyor.", "Uygulama", null); return true }
                }
            }
        }
        return false
    }

    private fun handleYt(ctx: Context, raw: String, ex: ExecutorService, mh: Handler, add: (String, String?, ChatAction?) -> Int, upd: (Int, String, String?, ChatAction?) -> Unit) {
        val isCh = raw.lowercase(Locale("tr", "TR")).let { it.contains("kanal") || it.contains("videolarından") }
        val q = raw.replace(Regex("(?i)\\b(bana|youtube['’]?da|youtube|kanalını|kanalı|kanalından|videolarından|videosunu|videosu|en son|son|bir|video|aç|oynat)\\b"), " ").replace(Regex("\\s+"), " ").trim().ifEmpty { raw }
        val idx = add("Tamam, \"$q\" için YouTube'u açıyorum...", "YouTube Deep Link", null)
        ex.execute {
            try {
                if (isCh) {
                    val path = AssistantEngine.extractFirstChannelPath(AssistantEngine.fetchHtml(ytUrl("results", q, "EgIQAg==")))
                    val chUrl = if (path != null) ytUrl(path.trimStart('/') + "/videos") else ytUrl("results", q)
                    val vid = if (path != null) AssistantEngine.extractFirstVideoId(AssistantEngine.fetchHtml(chUrl)) else null
                    mh.post {
                        if (vid != null) { upd(idx, "Tamam, \"$q\" kanalının en son videosunu oynatıyorum.", "YouTube • En Son Video", ChatAction("Tüm Videoları Gör", chUrl)); openYt(ctx, vid) }
                        else { upd(idx, "Tamam, \"$q\" kanalını tüm videolarıyla açıyorum.", "YouTube • Kanal", ChatAction("Kanalı Aç", chUrl)); openUrl(ctx, chUrl) }
                    }
                } else {
                    val sUrl = ytUrl("results", q)
                    val vid = AssistantEngine.extractFirstVideoId(AssistantEngine.fetchHtml(sUrl))
                    mh.post {
                        if (vid != null) { upd(idx, "Tamam, \"$q\" videosunu açıyorum.", "YouTube • Video", ChatAction("Arama Sonuçları", sUrl)); openYt(ctx, vid) }
                        else { upd(idx, "Tamam, \"$q\" için YouTube'u açıyorum.", "YouTube • Arama", ChatAction("YouTube'da Aç", sUrl)); openUrl(ctx, sUrl) }
                    }
                }
            } catch (e: Exception) {
                val fb = ytUrl("results", q)
                mh.post { upd(idx, "Tamam, \"$q\" için YouTube'u açıyorum.", "YouTube", ChatAction("YouTube'da Aç", fb)); openUrl(ctx, fb) }
            }
        }
    }
}
