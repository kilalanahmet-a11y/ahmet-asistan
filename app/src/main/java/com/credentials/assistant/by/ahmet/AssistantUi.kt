package com.credentials.assistant.by.ahmet

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class ChatAction(val label: String, val url: String)
data class ChatMessage(val text: String, val isUser: Boolean, val badge: String? = null, val action: ChatAction? = null, val webSearchQuery: String? = null)

object UiKit {
    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    fun roundedBg(ctx: Context, hex: String, r: Int, stroke: String? = null) = GradientDrawable().apply {
        setColor(Color.parseColor(hex))
        cornerRadius = dp(ctx, r).toFloat()
        if (stroke != null) setStroke(dp(ctx, 1), Color.parseColor(stroke))
    }
}

class ChatAdapter(
    private val items: List<ChatMessage>,
    private val onOpenUrl: (String) -> Unit,
    private val onWebSearch: (String) -> Unit
) : RecyclerView.Adapter<ChatAdapter.VH>() {

    inner class VH(val c: LinearLayout, val b: LinearLayout, val t: TextView, val bg: TextView, val btn: Button) : RecyclerView.ViewHolder(c)

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH {
        val ctx = p.context
        val c = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT).apply {
                topMargin = UiKit.dp(ctx, 6); bottomMargin = UiKit.dp(ctx, 6)
            }
        }
        val b = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 10), UiKit.dp(ctx, 14), UiKit.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val t = TextView(ctx).apply { setTextColor(Color.WHITE); textSize = 15f }
        val bg = TextView(ctx).apply { setTextColor(Color.parseColor("#8D96B2")); textSize = 11f; setPadding(0, UiKit.dp(ctx, 6), 0, 0) }
        val btn = Button(ctx).apply {
            setTextColor(Color.WHITE); textSize = 12f; isAllCaps = false; background = UiKit.roundedBg(ctx, "#2E5BFF", 10)
            setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 6), UiKit.dp(ctx, 12), UiKit.dp(ctx, 6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = UiKit.dp(ctx, 8) }
        }
        b.addView(t); b.addView(bg); b.addView(btn); c.addView(b); return VH(c, b, t, bg, btn)
    }

    override fun onBindViewHolder(h: VH, pos: Int) {
        val ctx = h.itemView.context
        val item = items[pos]
        h.t.text = item.text
        h.t.maxWidth = (ctx.resources.displayMetrics.widthPixels * 0.82).toInt()
        if (item.isUser) {
            h.c.gravity = Gravity.END; h.b.background = UiKit.roundedBg(ctx, "#2B59FF", 16); h.bg.visibility = View.GONE; h.btn.visibility = View.GONE
        } else {
            h.c.gravity = Gravity.START; h.b.background = UiKit.roundedBg(ctx, "#1B1F2E", 16, "#2D3348")
            h.bg.visibility = if (!item.badge.isNullOrBlank()) View.VISIBLE else View.GONE; h.bg.text = item.badge ?: ""
            when {
                item.action != null -> { h.btn.visibility = View.VISIBLE; h.btn.text = item.action.label; h.btn.setOnClickListener { onOpenUrl(item.action.url) } }
                !item.webSearchQuery.isNullOrBlank() -> { h.btn.visibility = View.VISIBLE; h.btn.text = "Web'de Ara"; h.btn.setOnClickListener { onWebSearch(item.webSearchQuery) } }
                else -> h.btn.visibility = View.GONE
            }
        }
    }

    override fun getItemCount() = items.size
}
