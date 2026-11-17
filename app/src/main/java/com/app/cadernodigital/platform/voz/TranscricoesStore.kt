package com.app.cadernodigital.platform.voz

import android.content.Context
import com.app.cadernodigital.core.voz.Transcricoes
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Onde ficam as transcrições de aula: um JSON por nota em `files/transcricoes/`, com o nome tirado
 * da chave da nota (a mesma que as gravações usam). Gravado inteiro num arquivo temporário e
 * renomeado, para um corte de energia não deixar o arquivo pela metade.
 */
object TranscricoesStore {

    private fun dir(ctx: Context) = File(ctx.filesDir, "transcricoes").apply { mkdirs() }

    private fun arquivo(ctx: Context, chave: String): File {
        val h = MessageDigest.getInstance("SHA-1").digest(chave.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir(ctx), "$h.json")
    }

    @Synchronized
    fun ler(ctx: Context, chave: String): Transcricoes {
        val f = arquivo(ctx, chave)
        if (!f.exists()) return Transcricoes(nota = chave)
        return runCatching { Transcricoes.deJson(JSONObject(f.readText())) }.getOrElse { Transcricoes(nota = chave) }
    }

    @Synchronized
    fun salvar(ctx: Context, t: Transcricoes) {
        t.lastModifiedAt = System.currentTimeMillis()
        val f = arquivo(ctx, t.nota)
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(t.paraJson().toString())
        if (!tmp.renameTo(f)) {
            f.delete()
            tmp.renameTo(f)
        }
    }
}
