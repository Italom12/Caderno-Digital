package com.app.cadernodigital.platform

import android.content.Context
import com.app.cadernodigital.core.ai.NoteHandwriting
import org.json.JSONObject
import java.io.File

/**
 * O cache da escrita à mão reconhecida: um JSON por nota em `files/indice_escrita/<uuid>.json`.
 * É só um cache (dá para refazer reconhecendo de novo), por isso falhas de leitura ou escrita
 * são engolidas.
 */
object HandwritingIndexStore {
    private const val DIR = "indice_escrita"

    private fun dir(ctx: Context) = File(ctx.filesDir, DIR)

    private fun fileOf(ctx: Context, uuid: String): File =
        File(dir(ctx), uuid.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")

    fun read(ctx: Context, uuid: String): NoteHandwriting? = runCatching {
        val f = fileOf(ctx, uuid)
        if (f.exists()) NoteHandwriting.fromJson(JSONObject(f.readText(Charsets.UTF_8))) else null
    }.getOrNull()

    fun write(ctx: Context, note: NoteHandwriting) {
        JsonStore(fileOf(ctx, note.uuid)).write(note.toJson())
    }

    /** Guarda o texto de uma página da nota [uuid] (em [uri], chamada [title]). */
    fun putPage(ctx: Context, uuid: String, uri: String, title: String, page: Int, text: String) {
        val now = System.currentTimeMillis()
        val cur = read(ctx, uuid) ?: NoteHandwriting.empty(uuid, uri, title)
        write(ctx, cur.withPage(page, text, now, uri, title))
    }

    /** Todos os índices guardados. */
    fun all(ctx: Context): List<NoteHandwriting> =
        dir(ctx).listFiles { f -> f.name.endsWith(".json") }.orEmpty().mapNotNull { f ->
            runCatching { NoteHandwriting.fromJson(JSONObject(f.readText(Charsets.UTF_8))) }.getOrNull()
        }

    /** Quantas páginas estão indexadas, somando todas as notas. */
    fun pageCount(ctx: Context): Int = all(ctx).sumOf { it.pages.size }
}
