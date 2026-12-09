package com.credentials.assistant.by.ahmet

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val prefsName = "asistan_prefs"
    private val keyPref = "gemini_key"
    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var rootContainer: LinearLayout
    private var selectedModelMode = "Auto"
    private val messages = mutableListOf<ChatMessage>()
    private val conversationHistory = mutableListOf<Pair<String, String>>()
    private lateinit var chatAdapter: ChatAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var inputEditText: EditText
    private val modelModes = listOf("Auto (Akıllı)", "gemini-4-hydrogen", "gemini-4-neon", "gemini-4-carbon", "gemini-3.8-flash", "gemini-3.5-flash-lite")

    private val speechLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!text.isNullOrEmpty() && ::inputEditText.isInitialized) { inputEditText.setText(text); handleUserPrompt(text) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#0F111A")
        rootContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#0F111A")); layoutParams = ViewGroup.LayoutParams(-1, -1) }
        setContentView(rootContainer)
        if (getSavedKey().isNullOrBlank()) showKeyScreen() else { showMainScreen(); handleAssist(intent) }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); if (!getSavedKey().isNullOrBlank()) handleAssist(intent) }
    private fun handleAssist(intent: Intent?) { val q = intent?.getStringExtra(Intent.EXTRA_TEXT) ?: intent?.getStringExtra("query"); if (!q.isNullOrBlank()) handleUserPrompt(q) }
    private fun getSavedKey(): String? = getSharedPreferences(prefsName, Context.MODE_PRIVATE).getString(keyPref, null)
    private fun saveKey(k: String) = getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().putString(keyPref, k.trim()).apply()
    private fun dp(v: Int) = UiKit.dp(this, v)
    private fun bg(hex: String, r: Int, s: String? = null) = UiKit.roundedBg(this, hex, r, s)

    private fun showKeyScreen() {
        rootContainer.removeAllViews()
        val w = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(24), dp(32), dp(24), dp(32)); layoutParams = LinearLayout.LayoutParams(-1, -1) }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(16)) }
        listOf("#4285F4", "#EA4335", "#FBBC05", "#34A853").forEach { row.addView(View(this).apply { background = bg(it, 20); layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { setMargins(dp(5), 0, dp(5), 0) } }) }
        w.addView(row)
        w.addView(TextView(this).apply { text = "Asistan Kurulumu"; setTextColor(Color.WHITE); textSize = 24f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER })
        w.addView(TextView(this).apply { text = "Gemini API anahtarınızı girin. Anahtarınız yalnızca cihazınızda saklanır."; setTextColor(Color.parseColor("#A4ACC4")); textSize = 14f; gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(24)) })
        val keyInput = EditText(this).apply {
            hint = "Gemini API Anahtarınızı girin"; setHintTextColor(Color.parseColor("#6E7690")); setTextColor(Color.WHITE); textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD; background = bg("#1A1D2B", 14, "#2F354B"); setPadding(dp(16), dp(14), dp(16), dp(14))
            setText(getSavedKey() ?: ""); layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        w.addView(keyInput)
        w.addView(Button(this).apply {
            text = "Kaydet ve Devam Et"; setTextColor(Color.WHITE); textSize = 15f; isAllCaps = false; background = bg("#4285F4", 14); setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) }
            setOnClickListener {
                val k = keyInput.text.toString().trim()
                if (k.length < 15) Toast.makeText(this@MainActivity, "Geçerli bir API anahtarı girin.", Toast.LENGTH_SHORT).show() else { saveKey(k); showMainScreen() }
            }
        })
        rootContainer.addView(w)
    }

    private fun showMainScreen() {
        rootContainer.removeAllViews()
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.parseColor("#161925")); setPadding(dp(16), dp(12), dp(12), dp(12)) }
        val tc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        tc.addView(TextView(this).apply { text = "Asistan"; setTextColor(Color.WHITE); textSize = 19f; setTypeface(null, Typeface.BOLD) })
        tc.addView(TextView(this).apply { text = "Klasik Komutlar + Gemini Auto"; setTextColor(Color.parseColor("#8E96B0")); textSize = 12f })
        top.addView(tc)

        val sp = Spinner(this).apply { background = bg("#232738", 10); setPadding(dp(8), dp(4), dp(8), dp(4)) }
        val sa = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, modelModes) {
            override fun getView(p: Int, c: View?, g: ViewGroup) = (super.getView(p, c, g) as TextView).apply { setTextColor(Color.parseColor("#DCE2F5")); textSize = 12f }
            override fun getDropDownView(p: Int, c: View?, g: ViewGroup) = (super.getDropDownView(p, c, g) as TextView).apply { setBackgroundColor(Color.parseColor("#1E2232")); setTextColor(Color.WHITE); setPadding(dp(14), dp(12), dp(14), dp(12)) }
        }
        sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); sp.adapter = sa
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { selectedModelMode = if (pos == 0) "Auto" else modelModes[pos] }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        top.addView(sp)
        top.addView(Button(this).apply {
            text = "API"; setTextColor(Color.parseColor("#9DB8FF")); textSize = 12f; isAllCaps = false; background = bg("#232738", 10); setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) }; setOnClickListener { showKeyScreen() }
        })
        rootContainer.addView(top)

        recyclerView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity).apply { stackFromEnd = true }; setPadding(dp(12), dp(10), dp(12), dp(10)); clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        chatAdapter = ChatAdapter(messages, { CommandRouter.openUrl(this, it) }, {
            val u = Uri.Builder().scheme("https").authority("www.google.com").appendPath("search").appendQueryParameter("q", it).build().toString()
            CommandRouter.openUrl(this, u)
        })
        recyclerView.adapter = chatAdapter; rootContainer.addView(recyclerView)

        if (messages.isEmpty()) addAssistant("Merhaba! İsterseniz sohbet edebilir, isterseniz \"YouTube'da Hayalhanem kanalını aç\", \"Saat 07:30'a alarm kur\" gibi komutlar verebilirsiniz.", "Hazır • Auto Mod")

        val cs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(dp(10), dp(4), dp(10), dp(6)) }
        val cr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("YouTube'da Hayalhanem kanalını aç", "Nasılsın?", "YouTube'da Minecraft videosu aç", "Saat 08:00'e alarm kur").forEach { s ->
            cr.addView(TextView(this).apply {
                text = s; setTextColor(Color.parseColor("#CBD5F5")); textSize = 12f; background = bg("#1E2232", 18, "#313852"); setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) }; setOnClickListener { handleUserPrompt(s) }
            })
        }
        cs.addView(cr); rootContainer.addView(cs)

        val ib = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.parseColor("#161925")); setPadding(dp(10), dp(10), dp(10), dp(12)) }
        ib.addView(ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_btn_speak_now); setColorFilter(Color.WHITE); background = bg("#252A3D", 22)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(8) }
            setOnClickListener {
                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR") }
                runCatching { speechLauncher.launch(i) }.onFailure { Toast.makeText(this@MainActivity, "Sesli komut başlatılamadı.", Toast.LENGTH_SHORT).show() }
            }
        })
        inputEditText = EditText(this).apply {
            hint = "Komut yazın veya sohbet edin..."; setHintTextColor(Color.parseColor("#6E7690")); setTextColor(Color.WHITE); textSize = 15f
            background = bg("#202435", 20, "#2F354B"); setPadding(dp(16), dp(10), dp(16), dp(10)); maxLines = 4; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        ib.addView(inputEditText)
        ib.addView(Button(this).apply {
            text = "Gönder"; setTextColor(Color.WHITE); textSize = 14f; isAllCaps = false; background = bg("#4285F4", 20); setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(-2, dp(44)).apply { leftMargin = dp(8) }
            setOnClickListener { val t = inputEditText.text.toString().trim(); if (t.isNotEmpty()) { inputEditText.setText(""); handleUserPrompt(t) } }
        })
        rootContainer.addView(ib)
    }

    private fun handleUserPrompt(prompt: String) {
        messages.add(ChatMessage(prompt, true)); chatAdapter.notifyItemInserted(messages.size - 1); recyclerView.scrollToPosition(messages.size - 1)
        if (CommandRouter.tryClassic(this, prompt, executor, mainHandler, { t, b, a -> addAssistant(t, b, a) }, { i, t, b, a -> updateAssistant(i, t, b, a) })) return
        val idx = addAssistant("Düşünüyorum...", selectedModelMode)
        callGemini(prompt, idx)
    }

    private fun callGemini(prompt: String, idx: Int) {
        val k = getSavedKey() ?: return
        val models = AssistantEngine.selectModelsForPrompt(selectedModelMode, prompt)
        executor.execute {
            var err = ""; var ok: String? = null; var used: String? = null
            for (m in models) { try { val r = AssistantEngine.executeGeminiRequest(k, m, conversationHistory, prompt); if (!r.isNullOrBlank()) { ok = r; used = m; break } } catch (e: Exception) { err = "$m: ${e.message}" } }
            mainHandler.post {
                if (ok != null && used != null) {
                    conversationHistory.add("user" to prompt); conversationHistory.add("model" to ok)
                    if (conversationHistory.size > 16) { conversationHistory.removeAt(0); conversationHistory.removeAt(0) }
                    updateAssistant(idx, ok.trim(), "${if (selectedModelMode == "Auto") "Auto" else "Manuel"} • $used", webSearchQuery = prompt)
                } else {
                    val u = Uri.Builder().scheme("https").authority("www.google.com").appendPath("search").appendQueryParameter("q", prompt).build().toString()
                    updateAssistant(idx, "Modellerden yanıt alınamadı ($err). Web sonuçlarına bakabilirsiniz.", "Hata", ChatAction("Web'de Ara", u))
                }
            }
        }
    }

    private fun addAssistant(t: String, b: String? = null, a: ChatAction? = null, webSearchQuery: String? = null): Int {
        messages.add(ChatMessage(t, false, b, a, webSearchQuery)); val i = messages.size - 1; chatAdapter.notifyItemInserted(i); recyclerView.scrollToPosition(i); return i
    }
    private fun updateAssistant(i: Int, t: String, b: String? = null, a: ChatAction? = null, webSearchQuery: String? = null) {
        if (i in messages.indices) { messages[i] = ChatMessage(t, false, b, a, webSearchQuery); chatAdapter.notifyItemChanged(i); recyclerView.scrollToPosition(i) }
    }
}
