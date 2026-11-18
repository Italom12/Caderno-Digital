package com.app.cadernodigital.platform.cloud

import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.app.cadernodigital.core.cloud.DriveApi
import com.app.cadernodigital.platform.LocalBackups
import com.app.cadernodigital.platform.NotebookBackup
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * O que fica guardado sobre o Google Drive: se a conta está vinculada, se vai junto do backup
 * automático, se só pelo Wi-Fi e a hora do último envio. O token NÃO é guardado: o Google Identity
 * entrega um novo a cada uso. Também guarda [uuid] e [lastModifiedAt] da configuração.
 */
object DriveSettings {
    private const val PREFS = "caderno_drive"
    private const val KEY_LINKED = "vinculado"
    private const val KEY_AUTO = "junto_do_automatico"
    private const val KEY_WIFI = "so_wifi"
    private const val KEY_LAST = "ultimo_envio"
    private const val KEY_UUID = "uuid"
    private const val KEY_MODIFIED = "lastModifiedAt"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun linked(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LINKED, false)
    fun setLinked(ctx: Context, on: Boolean) = touch(ctx) { putBoolean(KEY_LINKED, on) }

    /** Mandar ao Drive também o backup automático (quando ele roda). */
    fun withAuto(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO, false)
    fun setWithAuto(ctx: Context, on: Boolean) = touch(ctx) { putBoolean(KEY_AUTO, on) }

    /** O envio automático só acontece numa rede sem cobrança por uso (Wi-Fi). Padrão: ligado. */
    fun wifiOnly(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_WIFI, true)
    fun setWifiOnly(ctx: Context, on: Boolean) = touch(ctx) { putBoolean(KEY_WIFI, on) }

    fun lastUpload(ctx: Context): Long = prefs(ctx).getLong(KEY_LAST, 0L)
    fun setLastUpload(ctx: Context, at: Long) = prefs(ctx).edit().putLong(KEY_LAST, at).apply()

    /** Desvincula só neste aparelho (os backups no Drive continuam lá). */
    fun unlink(ctx: Context) = touch(ctx) { putBoolean(KEY_LINKED, false).putBoolean(KEY_AUTO, false).remove(KEY_LAST) }

    private inline fun touch(ctx: Context, block: android.content.SharedPreferences.Editor.() -> Unit) {
        val p = prefs(ctx)
        p.edit().apply {
            if (!p.contains(KEY_UUID)) putString(KEY_UUID, java.util.UUID.randomUUID().toString())
            putLong(KEY_MODIFIED, System.currentTimeMillis())
            block()
        }.apply()
    }
}

/**
 * Login no Google pela API Google Identity ([com.google.android.gms.auth.api.identity.AuthorizationClient]),
 * pedindo só o escopo `drive.file`. O cliente OAuth Android não tem ID no código: o Google casa o
 * pacote + SHA-1 do app com o cliente registrado no Google Cloud (veja docs/CHAVES.md).
 */
object DriveAuth {

    /** O login falhou porque o app ainda não foi registrado no Google Cloud (pacote + SHA-1). */
    class NotRegistered(cause: Throwable?) : Exception("cliente OAuth Android não registrado", cause)

    /** O usuário não concedeu a permissão (fechou a tela do Google ou recusou). */
    class NotGranted : Exception("permissão do Google não concedida")

    /** Ou já veio o token, ou é preciso mostrar a tela do Google ([pendingIntent]). */
    sealed class Outcome {
        class Token(val token: String) : Outcome()
        class NeedsUser(val pendingIntent: PendingIntent) : Outcome()
    }

    private fun request(): AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DriveApi.SCOPE))).build()

    /** Pede a autorização. IO (espera a Task do Google). */
    fun authorize(ctx: Context): Outcome {
        val result = try {
            Tasks.await(Identity.getAuthorizationClient(ctx.applicationContext).authorize(request()), 60, TimeUnit.SECONDS)
        } catch (e: java.util.concurrent.ExecutionException) {
            throw translate(e.cause ?: e)
        } catch (e: ApiException) {
            throw translate(e)
        }
        return outcomeOf(result)
    }

    /** O resultado da tela do Google (o Intent devolvido ao app). */
    fun fromIntent(ctx: Context, data: Intent?): String {
        val result = try {
            Identity.getAuthorizationClient(ctx.applicationContext).getAuthorizationResultFromIntent(data)
        } catch (e: ApiException) {
            throw translate(e)
        }
        return result.accessToken ?: throw NotGranted()
    }

    /** Sem tela: o token, se a permissão já foi dada; senão null (o backup automático só pula o Drive). */
    fun silentToken(ctx: Context): String? = runCatching { (authorize(ctx) as? Outcome.Token)?.token }.getOrNull()

    /** Descarta um token recusado pelo Drive (401) para o próximo pedido vir novo. IO. */
    fun clearToken(ctx: Context, token: String) {
        runCatching { GoogleAuthUtil.clearToken(ctx.applicationContext, token) }
    }

    private fun outcomeOf(r: AuthorizationResult): Outcome {
        if (r.hasResolution()) return Outcome.NeedsUser(r.pendingIntent ?: throw NotGranted())
        return Outcome.Token(r.accessToken ?: throw NotGranted())
    }

    private fun translate(t: Throwable): Throwable {
        val api = t as? ApiException
        return if (DriveApi.isUnregisteredAuthError(api?.statusCode, t.message)) NotRegistered(t) else t
    }
}

/**
 * Backup no Google Drive: envia o mesmo .zip do backup local para "Meu Drive/Caderno Digital Backup"
 * e restaura JUNTANDO (pelo uuid, com o mesmo merge do backup local). Nada é apagado, nem no
 * aparelho nem no Drive.
 */
object DriveBackup {

    /** O nome do aparelho, para mostrar na restauração ("Xiaomi 24091RPADG"). */
    fun deviceName(): String {
        val maker = Build.MANUFACTURER.orEmpty()
        val model = Build.MODEL.orEmpty()
        return if (model.lowercase(Locale.ROOT).startsWith(maker.lowercase(Locale.ROOT))) model else "$maker $model".trim()
    }

    /** Roda [call] com o token e, se o Drive disser 401 (token velho), tenta uma vez com um novo. */
    private fun <T> withToken(ctx: Context, token: String, call: (DriveClient) -> T): T = try {
        call(DriveClient(token))
    } catch (e: DriveClient.HttpError) {
        if (e.code != 401) throw e
        DriveAuth.clearToken(ctx, token)
        val fresh = (DriveAuth.authorize(ctx) as? DriveAuth.Outcome.Token)?.token ?: throw e
        call(DriveClient(fresh))
    }

    /** Faz um backup local novo e manda ao Drive. [token] já pedido ANTES de montar o zip. IO. */
    suspend fun backupAndUpload(ctx: Context, treeUri: String, token: String, progress: (Int, Int) -> Unit = { _, _ -> }): LocalBackups.Entry {
        val entry = LocalBackups.create(ctx, treeUri, progress)
        upload(ctx, token, entry)
        return entry
    }

    /** Envia um backup local já feito. IO. */
    fun upload(ctx: Context, token: String, entry: LocalBackups.Entry) {
        withToken(ctx, token) { client ->
            ctx.contentResolver.openInputStream(entry.uri)?.use { input -> client.upload(entry.name, input, entry.size, deviceName()) }
                ?: error("Não foi possível ler o backup")
        }
        DriveSettings.setLastUpload(ctx, System.currentTimeMillis())
    }

    /** Os backups guardados no Drive, mais novos primeiro. IO. */
    fun list(ctx: Context, token: String): List<DriveApi.Item> = withToken(ctx, token) { it.listBackups() }

    /** Baixa [item] para um temporário do app e junta com o caderno em [treeUri]. O temporário sai no fim. IO. */
    suspend fun restore(ctx: Context, treeUri: String, token: String, item: DriveApi.Item): NotebookBackup.Result {
        // Fora do cache: o sistema pode limpar o cache no meio do download (lição do código de referência).
        val dir = File(ctx.filesDir, "drive-tmp").apply { mkdirs() }
        val tmp = File.createTempFile("restaurar", ".zip", dir)
        try {
            withToken(ctx, token) { it.download(item.id, tmp) }
            LocalBackups.lock.lock()
            try {
                return tmp.inputStream().use { NotebookBackup.merge(ctx, treeUri, it) }
            } finally { LocalBackups.lock.unlock() }
        } finally {
            tmp.delete()
        }
    }

    /** Há rede agora e, se o usuário pediu "só Wi-Fi", ela não é cobrada por uso. */
    fun networkAllows(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        return !DriveSettings.wifiOnly(ctx) || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    /**
     * Depois do backup automático: manda ao Drive também, se o usuário pediu, a conta está vinculada,
     * a rede permite e a permissão do Google já foi dada (sem tela). Falha aqui não desfaz o backup local.
     */
    fun afterAutoBackup(ctx: Context, entry: LocalBackups.Entry) {
        if (!DriveSettings.linked(ctx) || !DriveSettings.withAuto(ctx)) return
        if (!networkAllows(ctx)) return
        val token = DriveAuth.silentToken(ctx) ?: return
        runCatching { upload(ctx, token, entry) }
    }
}
