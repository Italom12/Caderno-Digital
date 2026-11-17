package com.app.cadernodigital.platform

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.app.cadernodigital.core.quick.QuickData
import com.app.cadernodigital.core.quick.QuickJson
import com.app.cadernodigital.core.quick.QuickLogic
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * As notas rápidas no armazenamento interno do app: um JSON em `files/rapidas/notas_rapidas.json`.
 * A cópia em memória ([data]) é estado do Compose, então as telas se atualizam sozinhas; cada
 * mudança é gravada em segundo plano (só a mais recente, se vierem várias seguidas), num arquivo
 * temporário que depois troca de nome — um desligamento no meio nunca deixa o arquivo pela metade.
 */
object QuickNotesStore {
    /** O nome da entrada das notas rápidas dentro do .zip de backup. */
    const val BACKUP_ENTRY = "notas_rapidas.json"

    private val lock = Any()
    private var loaded = false
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "notas-rapidas").apply { isDaemon = true } }
    private val dirty = AtomicBoolean(false)

    var data by mutableStateOf(QuickData())
        private set

    private fun file(ctx: Context) = File(File(ctx.applicationContext.filesDir, "rapidas"), "notas_rapidas.json")

    /** Carrega do arquivo na primeira vez; depois devolve a cópia em memória. */
    fun load(ctx: Context): QuickData = synchronized(lock) {
        if (!loaded) {
            data = read(file(ctx))
            loaded = true
        }
        data
    }

    /** Muda os dados com [change] e grava. [now] = gravar já, nesta linha (quem pode morrer logo depois, como um alarme). */
    fun update(ctx: Context, now: Boolean = false, change: (QuickData) -> QuickData) {
        synchronized(lock) {
            load(ctx)
            data = change(data)
        }
        val f = file(ctx)
        // Quem grava sempre pega a versão mais recente da memória, então uma gravação atrasada nunca volta no tempo.
        if (now) {
            synchronized(writer) { write(f, synchronized(lock) { data }) }
        } else if (dirty.compareAndSet(false, true)) {
            writer.execute {
                dirty.set(false)
                synchronized(writer) { write(f, synchronized(lock) { data }) }
            }
        }
    }

    /** O JSON para o backup. */
    fun exportBytes(ctx: Context): ByteArray = QuickJson.encode(load(ctx)).toString().toByteArray(Charsets.UTF_8)

    /** Junta as notas rápidas de um backup com as do aparelho (pelo uuid, fica a mais nova) e reagenda os lembretes. */
    fun mergeBackup(ctx: Context, bytes: ByteArray) {
        val theirs = runCatching { QuickJson.decode(JSONObject(bytes.toString(Charsets.UTF_8))) }.getOrNull() ?: return
        update(ctx, now = true) { QuickLogic.merge(it, theirs) }
        QuickReminders.rescheduleAll(ctx)
    }

    private fun read(f: File): QuickData {
        if (!f.exists()) return QuickData()
        return try {
            QuickJson.decode(JSONObject(f.readText(Charsets.UTF_8)))
        } catch (_: Exception) {
            // Arquivo ilegível: guarda de lado (nunca apaga) antes de começar de novo.
            runCatching { f.renameTo(File(f.parentFile, "notas_rapidas.ilegivel-${System.currentTimeMillis()}.json")) }
            QuickData()
        }
    }

    private fun write(f: File, d: QuickData) {
        try {
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, "${f.name}.tmp")
            tmp.writeText(QuickJson.encode(d).toString(), Charsets.UTF_8)
            if (!tmp.renameTo(f)) {
                // Alguns sistemas não trocam por cima: copia e só então apaga o temporário.
                tmp.copyTo(f, overwrite = true)
                tmp.delete()
            }
        } catch (_: Exception) {
            // Tenta de novo na próxima mudança; a cópia em memória continua valendo.
        }
    }
}
