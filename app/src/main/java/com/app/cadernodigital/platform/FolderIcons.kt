package com.app.cadernodigital.platform

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONObject

/**
 * O ícone escolhido para cada pasta, guardado no aparelho pela chave da pasta. Cada escolha tem
 * uuid e data de alteração, como o resto do que o app guarda.
 */
object FolderIcons {
    private const val PREFS = "caderno_icones_pasta"

    /** Os ícones que dá para escolher (o nome guardado). */
    val ALL = listOf("livro", "estrela", "coracao", "trabalho", "escola", "ideia", "musica", "casa", "viagem", "dinheiro", "saude", "foto")

    /** Muda a cada escolha, para as pastas na tela se redesenharem. */
    val version = mutableIntStateOf(0)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(ctx: Context, key: String): String? = runCatching {
        JSONObject(prefs(ctx).getString(key, null) ?: return null).optString("icone").takeIf { it in ALL }
    }.getOrNull()

    /** Põe o ícone [icon] na pasta [key] (null tira). */
    fun set(ctx: Context, key: String, icon: String?) {
        val p = prefs(ctx)
        if (icon == null) p.edit().remove(key).apply() else {
            val uuid = runCatching { JSONObject(p.getString(key, null) ?: "{}").optString("uuid") }.getOrNull()?.takeIf { it.isNotEmpty() }
                ?: java.util.UUID.randomUUID().toString()
            p.edit().putString(key, JSONObject().put("uuid", uuid).put("icone", icon).put("alterado", System.currentTimeMillis()).toString()).apply()
        }
        version.intValue++
    }
}
