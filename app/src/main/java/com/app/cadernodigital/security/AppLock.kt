package com.app.cadernodigital.security

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.app.cadernodigital.core.security.LockTimer
import com.app.cadernodigital.core.security.LockedItem
import com.app.cadernodigital.core.security.LockedItems
import com.app.cadernodigital.core.security.PinHash
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

/**
 * Bloqueio do app, de notas e de pastas (seção 1.4). As escolhas e a lista do que está bloqueado
 * ficam no aparelho (SharedPreferences); o PIN só como hash com sal. O que já foi desbloqueado nesta
 * sessão fica liberado até o app passar do tempo em segundo plano escolhido.
 */
object AppLock {
    private const val PREFS = "caderno_bloqueio"
    private const val K_APP = "app"
    private const val K_TIMEOUT = "minutos"
    private const val K_BIO = "biometria"
    private const val K_PIN = "pin"
    private const val K_RECENTS = "esconder_recentes"
    private const val K_ITEMS = "itens"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // --- escolhas ---

    fun appLockEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(K_APP, false) && hasAnyMethod(ctx)
    fun setAppLock(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean(K_APP, on).apply(); bump() }

    fun timeoutMinutes(ctx: Context): Int = prefs(ctx).getInt(K_TIMEOUT, 5)
    fun setTimeoutMinutes(ctx: Context, m: Int) { prefs(ctx).edit().putInt(K_TIMEOUT, m).apply(); bump() }

    fun biometricEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(K_BIO, true)
    fun setBiometric(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean(K_BIO, on).apply(); bump() }

    fun hideInRecents(ctx: Context): Boolean = prefs(ctx).getBoolean(K_RECENTS, false)
    fun setHideInRecents(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean(K_RECENTS, on).apply(); bump() }

    fun hasPin(ctx: Context): Boolean = prefs(ctx).getString(K_PIN, null) != null
    fun setPin(ctx: Context, pin: String) { prefs(ctx).edit().putString(K_PIN, PinHash.create(pin)).apply(); bump() }
    fun clearPin(ctx: Context) { prefs(ctx).edit().remove(K_PIN).apply(); bump() }
    fun checkPin(ctx: Context, pin: String): Boolean = PinHash.verify(pin, prefs(ctx).getString(K_PIN, null))

    /** Se há como desbloquear: um PIN do app ou a biometria/credencial do aparelho. */
    fun hasAnyMethod(ctx: Context): Boolean = hasPin(ctx) || (biometricEnabled(ctx) && Biometrics.available(ctx))

    // --- itens bloqueados ---

    fun items(ctx: Context): List<LockedItem> = runCatching {
        val arr = JSONArray(prefs(ctx).getString(K_ITEMS, "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            LockedItem(o.getString("uuid"), o.getString("chave"), o.optString("nome"), o.optBoolean("pasta"), o.optLong("lastModifiedAt"))
        }
    }.getOrDefault(emptyList())

    private fun saveItems(ctx: Context, list: List<LockedItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("uuid", it.uuid).put("chave", it.key).put("nome", it.name).put("pasta", it.folder).put("lastModifiedAt", it.lastModifiedAt))
        }
        prefs(ctx).edit().putString(K_ITEMS, arr.toString()).apply()
        bump()
    }

    fun lockItem(ctx: Context, uri: String, name: String, folder: Boolean) {
        saveItems(ctx, LockedItems.add(items(ctx), keyOf(uri), name, folder, System.currentTimeMillis(), java.util.UUID.randomUUID().toString()))
    }

    fun unlockItemForGood(ctx: Context, uri: String) = saveItems(ctx, LockedItems.remove(items(ctx), keyOf(uri)))

    fun removeByKey(ctx: Context, key: String) = saveItems(ctx, LockedItems.remove(items(ctx), key))

    /** Se [uri] está marcado como bloqueado (ele ou uma pasta acima dele), desbloqueado agora ou não. */
    fun isMarked(ctx: Context, uri: String): Boolean = LockedItems.isCovered(items(ctx), keyOf(uri))

    /** Se o conteúdo de [uri] deve ficar escondido agora (miniaturas, widget, papel de parede, exportação). */
    fun hidesContent(ctx: Context, uri: String): Boolean {
        val item = LockedItems.coveringItem(items(ctx), keyOf(uri)) ?: return false
        return item.key !in unlockedKeys
    }

    /** Se o item marcado está bloqueado de verdade (com PIN ou biometria disponível para abrir). */
    fun needsUnlock(ctx: Context, uri: String): Boolean = hidesContent(ctx, uri) && hasAnyMethod(ctx)

    /** A identidade do documento por trás de [uri], igual à que o editor usa nos seus índices. */
    fun keyOf(uri: String): String = runCatching {
        val u = android.net.Uri.parse(uri)
        "${u.authority}|${android.provider.DocumentsContract.getDocumentId(u)}"
    }.getOrDefault(uri)

    // --- sessão ---

    /** Aumenta a cada mudança, para as telas se redesenharem. */
    var version by mutableIntStateOf(0)
        private set
    private fun bump() { version++ }

    /** Se o app inteiro está trancado agora (a tela de bloqueio cobre tudo). */
    var appLocked by mutableStateOf(false)
        private set

    private val unlockedKeys: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    private var backgroundSince: Long? = null
    private var started = false

    /** O app abriu do zero ou voltou para a frente. */
    fun onForeground(ctx: Context) {
        val now = System.currentTimeMillis()
        val expired = !started || LockTimer.shouldLock(backgroundSince, now, timeoutMinutes(ctx))
        started = true
        backgroundSince = null
        if (expired) {
            if (unlockedKeys.isNotEmpty()) { unlockedKeys.clear(); bump() }
            if (appLockEnabled(ctx)) appLocked = true
        }
    }

    /** O app saiu da tela. */
    fun onBackground() {
        if (backgroundSince == null) backgroundSince = System.currentTimeMillis()
    }

    fun markAppUnlocked() { appLocked = false }

    /** Tranca de novo tudo o que foi aberto nesta sessão. */
    fun lockNow(ctx: Context) {
        unlockedKeys.clear()
        if (appLockEnabled(ctx)) appLocked = true
        bump()
    }

    // --- pedidos de desbloqueio (mostrados pela [LockOverlay]) ---

    /** Um pedido de desbloqueio esperando o usuário: [title] diz o que está sendo aberto. */
    class Request(val title: String, val finish: (Boolean) -> Unit)

    var request by mutableStateOf<Request?>(null)
        internal set

    /** Pede o desbloqueio (biometria ou PIN) e devolve se deu certo. Na thread principal. */
    suspend fun ask(title: String): Boolean = suspendCancellableCoroutine { cont ->
        request?.finish?.invoke(false)
        val r = Request(title) { ok ->
            request = null
            if (cont.isActive) cont.resume(ok)
        }
        request = r
        cont.invokeOnCancellation { if (request === r) request = null }
    }

    /**
     * Antes de abrir [uri]: se ela está bloqueada, pede o desbloqueio. True quando pode abrir.
     * Depois de desbloqueada, a nota (ou a pasta dela) fica liberada até o próximo bloqueio.
     */
    suspend fun allowOpen(ctx: Context, uri: String, title: String): Boolean {
        if (!needsUnlock(ctx, uri)) return true
        val item = LockedItems.coveringItem(items(ctx), keyOf(uri)) ?: return true
        if (!ask(title)) return false
        unlockedKeys.add(item.key)
        bump()
        return true
    }
}
