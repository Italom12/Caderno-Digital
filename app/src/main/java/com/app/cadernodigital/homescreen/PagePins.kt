package com.app.cadernodigital.homescreen

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/**
 * Uma página "fixada" fora do app: num widget, no papel de parede ou na notificação fixa.
 * Guardada no aparelho com [uuid] e [lastModifiedAt], como toda entidade do app.
 */
data class PagePin(
    val uuid: String,
    val uri: String,
    val name: String,
    val page: Int,
    val lastModifiedAt: Long,
    /** Só no papel de parede: 1 = tela inicial, 2 = tela de bloqueio, 3 = as duas. */
    val target: Int = 0,
) {
    fun toJson(): String = JSONObject().put("uuid", uuid).put("uri", uri).put("nome", name).put("pagina", page)
        .put("lastModifiedAt", lastModifiedAt).put("alvo", target).toString()

    companion object {
        fun parse(s: String?): PagePin? = runCatching {
            val o = JSONObject(s ?: return null)
            PagePin(o.getString("uuid"), o.getString("uri"), o.optString("nome"), o.optInt("pagina"), o.optLong("lastModifiedAt"), o.optInt("alvo"))
        }.getOrNull()

        fun new(uri: String, name: String, page: Int, target: Int = 0) =
            PagePin(java.util.UUID.randomUUID().toString(), uri, name, page, System.currentTimeMillis(), target)
    }
}

/** Onde as páginas fixadas ficam guardadas: uma por widget, uma para o papel de parede e uma para a notificação. */
object PagePins {
    private const val PREFS = "caderno_paginas_fixadas"
    private const val WALLPAPER = "papel_de_parede"
    private const val NOTIFICATION = "notificacao"
    private const val WALLPAPER_STAMP = "papel_de_parede_versao"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun widget(ctx: Context, appWidgetId: Int): PagePin? = PagePin.parse(prefs(ctx).getString("widget_$appWidgetId", null))
    fun setWidget(ctx: Context, appWidgetId: Int, pin: PagePin) { prefs(ctx).edit().putString("widget_$appWidgetId", pin.toJson()).apply() }
    fun removeWidget(ctx: Context, appWidgetId: Int) { prefs(ctx).edit().remove("widget_$appWidgetId").apply() }

    fun wallpaper(ctx: Context): PagePin? = PagePin.parse(prefs(ctx).getString(WALLPAPER, null))
    fun setWallpaper(ctx: Context, pin: PagePin?) {
        prefs(ctx).edit().apply { if (pin == null) remove(WALLPAPER) else putString(WALLPAPER, pin.toJson()) }.apply()
    }

    /** A versão da nota da última vez que o papel de parede foi aplicado (para atualizar sozinho só quando ela muda). */
    fun wallpaperStamp(ctx: Context): String? = prefs(ctx).getString(WALLPAPER_STAMP, null)
    fun setWallpaperStamp(ctx: Context, stamp: String?) { prefs(ctx).edit().putString(WALLPAPER_STAMP, stamp).apply() }

    fun notification(ctx: Context): PagePin? = PagePin.parse(prefs(ctx).getString(NOTIFICATION, null))
    fun setNotification(ctx: Context, pin: PagePin?) {
        prefs(ctx).edit().apply { if (pin == null) remove(NOTIFICATION) else putString(NOTIFICATION, pin.toJson()) }.apply()
    }
}

/**
 * Abrir uma nota numa página vindo de fora do app (widget, notificação). O pedido vai num intent
 * para a EditorActivity; ela guarda o pedido aqui e a tela principal o atende.
 */
object OpenNoteRequest {
    const val EXTRA_URI = "com.app.cadernodigital.ABRIR_NOTA"
    const val EXTRA_PAGE = "com.app.cadernodigital.ABRIR_PAGINA"

    var pending by mutableStateOf<Pair<String, Int>?>(null)

    fun intent(ctx: Context, uri: String, page: Int): Intent =
        Intent(ctx, com.app.cadernodigital.EditorActivity::class.java)
            .setAction("com.app.cadernodigital.ABRIR_NOTA.$uri#$page") // único por nota/página, para os PendingIntents não se misturarem
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_URI, uri)
            .putExtra(EXTRA_PAGE, page)

    /** Lê o pedido de [intent], se houver. */
    fun take(intent: Intent?) {
        val uri = intent?.getStringExtra(EXTRA_URI) ?: return
        pending = uri to intent.getIntExtra(EXTRA_PAGE, 0).coerceAtLeast(0)
        intent.removeExtra(EXTRA_URI)
    }
}
