package com.optimo.tor

import android.content.Context
import android.graphics.Typeface
import android.widget.LinearLayout
import android.widget.TextView

/** Pequeñas ayudas para construir las pantallas por código. */
object Ui {
    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun titulo(ctx: Context, texto: String): TextView = TextView(ctx).apply {
        text = texto
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        alpha = 0.7f
        setPadding(0, dp(ctx, 24), 0, dp(ctx, 6))
    }

    fun nota(ctx: Context, texto: String): TextView = TextView(ctx).apply {
        text = texto
        textSize = 12f
        alpha = 0.6f
        setPadding(0, dp(ctx, 4), 0, dp(ctx, 4))
    }

    fun parametros(ctx: Context, alto: Int = LinearLayout.LayoutParams.WRAP_CONTENT, arriba: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, alto).apply { topMargin = dp(ctx, arriba) }

    fun bytes(n: Long): String = when {
        n < 1024L -> "$n B"
        n < 1024L * 1024L -> String.format("%.1f KB", n / 1024.0)
        n < 1024L * 1024L * 1024L -> String.format("%.1f MB", n / (1024.0 * 1024.0))
        else -> String.format("%.2f GB", n / (1024.0 * 1024.0 * 1024.0))
    }

    fun duracion(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val seg = s % 60
        return if (h > 0) String.format("%d h %02d min", h, m) else if (m > 0) String.format("%d min %02d s", m, seg) else "$seg s"
    }
}
