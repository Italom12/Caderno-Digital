package com.app.cadernodigital.platform.webdav

import android.content.Context
import com.app.cadernodigital.core.webdav.WebDavXml
import com.app.cadernodigital.platform.LocalBackups
import com.app.cadernodigital.platform.NotebookBackup
import java.io.File

/**
 * Backup no WebDAV: envia o mesmo .zip do backup local e restaura JUNTANDO (pelo uuid, com o
 * mesmo merge do backup local). Nada no aparelho é apagado e nada no servidor é apagado.
 */
object WebDavBackup {

    /** Faz um backup local novo e manda o arquivo dele ao servidor. IO. */
    suspend fun backupAndUpload(ctx: Context, treeUri: String, progress: (Int, Int) -> Unit = { _, _ -> }): LocalBackups.Entry {
        val cfg = WebDavSettings.load(ctx) ?: error("WebDAV não configurado")
        val entry = LocalBackups.create(ctx, treeUri, progress)
        upload(ctx, cfg, entry)
        return entry
    }

    /** Envia um backup local já feito. IO. */
    fun upload(ctx: Context, cfg: WebDavSettings.Config, entry: LocalBackups.Entry) {
        val client = WebDavClient(cfg)
        ctx.contentResolver.openInputStream(entry.uri)?.use { input -> client.upload(entry.name, input, entry.size) }
            ?: error("Não foi possível ler o backup")
        WebDavSettings.setLastUpload(ctx, System.currentTimeMillis())
    }

    /** Os backups guardados no servidor. IO. */
    fun list(ctx: Context): List<WebDavXml.Item> {
        val cfg = WebDavSettings.load(ctx) ?: return emptyList()
        return WebDavClient(cfg).listBackups()
    }

    /** Baixa [name] para um arquivo temporário e junta com o caderno em [treeUri]. O temporário sai no fim. IO. */
    suspend fun restore(ctx: Context, treeUri: String, name: String): NotebookBackup.Result {
        val cfg = WebDavSettings.load(ctx) ?: error("WebDAV não configurado")
        val dir = File(ctx.cacheDir, "webdav").apply { mkdirs() }
        val tmp = File.createTempFile("restaurar", ".zip", dir)
        try {
            WebDavClient(cfg).download(name, tmp)
            LocalBackups.lock.lock()
            try {
                return tmp.inputStream().use { NotebookBackup.merge(ctx, treeUri, it) }
            } finally { LocalBackups.lock.unlock() }
        } finally {
            tmp.delete()
        }
    }

    /** Depois do backup automático: manda ao servidor também, se o usuário pediu. Falha aqui não desfaz o backup local. */
    fun afterAutoBackup(ctx: Context, entry: LocalBackups.Entry) {
        if (!WebDavSettings.withAuto(ctx)) return
        val cfg = WebDavSettings.load(ctx) ?: return
        runCatching { upload(ctx, cfg, entry) }
    }
}
