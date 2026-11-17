package com.app.cadernodigital.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import com.app.cadernodigital.R
import java.io.File

/**
 * "Enviar para o NotebookLM" (seção 10): o NotebookLM não tem API gratuita e não usamos clientes
 * não oficiais, então o envio é o compartilhamento comum do Android — apontado direto para o app
 * oficial quando ele está instalado, e o compartilhamento normal quando não está.
 */
object NotebookLm {
    /** O pacote do app oficial do NotebookLM no Android. */
    const val PACOTE = "com.google.android.apps.labs.language.tailwind"

    fun instalado(ctx: Context): Boolean = runCatching {
        @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(PACOTE, 0)
        true
    }.getOrDefault(false)

    /** A pasta de compartilhamento (a mesma do provedor de arquivos), limpa a cada envio. IO. */
    fun pastaLimpa(ctx: Context): File =
        File(ctx.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }

    /**
     * Abre o envio de [file] ([mime], chamado [titulo]) no NotebookLM; sem o app (ou se ele não aceitar
     * esse tipo), abre o compartilhamento normal. [file] precisa estar em cache/share.
     */
    fun enviar(ctx: Context, file: File, titulo: String, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val base = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, titulo)
            putExtra(Intent.EXTRA_TITLE, titulo)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (instalado(ctx)) {
            val direto = Intent(base).setPackage(PACOTE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            @Suppress("DEPRECATION") val aceita = ctx.packageManager.queryIntentActivities(direto, 0).isNotEmpty()
            if (aceita) {
                try {
                    ctx.startActivity(direto)
                    return
                } catch (_: ActivityNotFoundException) {
                    // segue para o compartilhamento normal
                }
            }
        }
        ctx.startActivity(
            Intent.createChooser(base, ctx.getString(R.string.nlm_compartilhar_titulo, titulo)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
