package com.app.cadernodigital.core.quick

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

/*
 * Notas rápidas (seção 2.2 da especificação): cartões com título, texto ou lista de verificação,
 * cor, fixar, etiquetas, arquivo, lixeira e lembretes. Aqui fica só o modelo e a lógica pura
 * (sem Android), para os testes JVM; a gravação e os alarmes ficam em platform/.
 */

/** Repetição de um lembrete. A [key] é o que vai para o arquivo. */
enum class Repeat(val key: String) {
    NONE("nao"), DAILY("diario"), WEEKLY("semanal");

    companion object {
        fun of(key: String?): Repeat = entries.firstOrNull { it.key == key } ?: NONE
    }
}

/** Um item de lista de verificação; [indent] 1 = subitem. */
data class CheckItem(
    val uuid: String,
    val text: String,
    val checked: Boolean = false,
    val indent: Int = 0,
    val lastModifiedAt: Long,
)

/** Uma nota rápida. [trashedAt] > 0 = está na lixeira desde então. [color] é a chave da cor do cartão ("" = sem cor). */
data class QuickNote(
    val uuid: String,
    val title: String = "",
    val text: String = "",
    val isList: Boolean = false,
    val items: List<CheckItem> = emptyList(),
    val color: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val trashedAt: Long = 0L,
    val labels: List<String> = emptyList(),
    val createdAt: Long,
    val lastModifiedAt: Long,
) {
    val trashed: Boolean get() = trashedAt > 0L

    /** Sem nada escrito: uma nota assim, recém-criada, some ao fechar. */
    fun isBlank(): Boolean = title.isBlank() && text.isBlank() && items.all { it.text.isBlank() }
}

/** Uma etiqueta (o nome aparece nos cartões e nos filtros). */
data class QuickLabel(val uuid: String, val name: String, val lastModifiedAt: Long)

/**
 * Um lembrete da nota [noteUuid]: dispara em [at] (epoch ms); se repete, [at] avança para o
 * próximo horário depois de cada disparo. [done] = já disparou (sem repetição) ou foi cancelado:
 * fica guardado para que a junção de backups não o ressuscite.
 */
data class Reminder(
    val uuid: String,
    val noteUuid: String,
    val at: Long,
    val repeat: Repeat = Repeat.NONE,
    val done: Boolean = false,
    val lastModifiedAt: Long,
)

/** Tudo das notas rápidas, como vai para o arquivo e para o backup. */
data class QuickData(
    val notes: List<QuickNote> = emptyList(),
    val labels: List<QuickLabel> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
) {
    fun note(uuid: String): QuickNote? = notes.firstOrNull { it.uuid == uuid }

    /** O lembrete ativo da nota, se houver. */
    fun reminderOf(noteUuid: String): Reminder? = reminders.firstOrNull { it.noteUuid == noteUuid && !it.done }
}

object QuickLogic {
    fun newId(): String = UUID.randomUUID().toString()

    /**
     * Junta duas listas pelo uuid: só numa → entra; nas duas → fica a modificada por último
     * (empate: a de [mine]). Nada é apagado. A ordem segue [mine], com as novas no fim.
     */
    fun <T> mergeByUuid(mine: List<T>, theirs: List<T>, uuid: (T) -> String, modified: (T) -> Long): List<T> {
        val theirsById = LinkedHashMap<String, T>()
        theirs.forEach { theirsById[uuid(it)] = it }
        val out = ArrayList<T>(mine.size + theirs.size)
        val seen = HashSet<String>()
        for (m in mine) {
            val id = uuid(m)
            if (!seen.add(id)) continue
            val t = theirsById[id]
            out += if (t != null && modified(t) > modified(m)) t else m
        }
        for ((id, t) in theirsById) if (seen.add(id)) out += t
        return out
    }

    /** Junta as notas, etiquetas e lembretes do aparelho ([mine]) com os de um backup ([theirs]). */
    fun merge(mine: QuickData, theirs: QuickData): QuickData = QuickData(
        notes = mergeByUuid(mine.notes, theirs.notes, { it.uuid }, { it.lastModifiedAt }),
        labels = mergeByUuid(mine.labels, theirs.labels, { it.uuid }, { it.lastModifiedAt }),
        reminders = mergeByUuid(mine.reminders, theirs.reminders, { it.uuid }, { it.lastModifiedAt }),
    )

    /** Ordem da grade: fixadas primeiro; dentro de cada grupo, a mexida por último primeiro. */
    fun ordered(notes: List<QuickNote>): List<QuickNote> =
        notes.sortedWith(compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.lastModifiedAt })

    /** Os itens a fazer (na ordem do usuário) e os concluídos (também na ordem), que vão para baixo. */
    fun splitItems(items: List<CheckItem>): Pair<List<CheckItem>, List<CheckItem>> = items.partition { !it.checked }

    /** A lista como aparece: os marcados embaixo, sem mudar a ordem dentro de cada parte. */
    fun orderedItems(items: List<CheckItem>): List<CheckItem> = splitItems(items).let { it.first + it.second }

    /** Fração de itens marcados (0 sem itens). */
    fun progress(items: List<CheckItem>): Float {
        val real = items.filter { it.text.isNotBlank() }
        return if (real.isEmpty()) 0f else real.count { it.checked }.toFloat() / real.size
    }

    /**
     * O próximo disparo de um lembrete marcado para [at], visto em [now]: o próprio [at] se ainda
     * não passou; senão, sem repetição, null; com repetição, o primeiro horário depois de [now]
     * que cai no mesmo horário de relógio (no fuso [zone], respeitando o horário de verão).
     */
    fun nextFire(at: Long, repeat: Repeat, now: Long, zone: ZoneId): Long? {
        if (at > now) return at
        val step = when (repeat) {
            Repeat.NONE -> return null
            Repeat.DAILY -> 1L
            Repeat.WEEKLY -> 7L
        }
        val start = Instant.ofEpochMilli(at).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        // Pula direto para perto de hoje, sem andar dia a dia desde um lembrete antigo.
        val jumps = (ChronoUnit.DAYS.between(start.toLocalDate(), today) / step).coerceAtLeast(0)
        var t = start.plusDays(jumps * step)
        while (t.toInstant().toEpochMilli() <= now) t = t.plusDays(step)
        return t.toInstant().toEpochMilli()
    }

    /** A nota tem [query] no título, no texto, nos itens ou no nome de uma etiqueta? Sem diferenciar maiúsculas e acentos. */
    fun matches(note: QuickNote, query: String, labelNames: Map<String, String> = emptyMap()): Boolean {
        val q = fold(query.trim())
        if (q.isEmpty()) return true
        return fold(note.title).contains(q) || fold(note.text).contains(q) ||
            note.items.any { fold(it.text).contains(q) } ||
            note.labels.any { id -> labelNames[id]?.let { fold(it).contains(q) } == true }
    }

    private fun fold(s: String): String =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    /** Texto → lista: uma linha por item; "☑", "[x]" marcam; "☐", "[ ]", "-", "*" e "•" saem; espaços no começo viram subitem. */
    fun textToItems(text: String, now: Long, newId: () -> String = ::newId): List<CheckItem> =
        text.lines().filter { it.isNotBlank() }.map { raw ->
            val indent = if (raw.startsWith("  ") || raw.startsWith("\t")) 1 else 0
            var line = raw.trim()
            var checked = false
            for (p in listOf("☑", "[x]", "[X]")) if (line.startsWith(p)) { checked = true; line = line.removePrefix(p); break }
            for (p in listOf("☐", "[ ]", "- ", "* ", "• ")) if (line.startsWith(p)) { line = line.removePrefix(p); break }
            CheckItem(newId(), line.trim(), checked, indent, now)
        }

    /** Lista → texto: um item por linha, subitens com recuo; marcados e desmarcados viram só texto. */
    fun itemsToText(items: List<CheckItem>): String =
        items.filter { it.text.isNotBlank() }.joinToString("\n") { (if (it.indent > 0) "  " else "") + it.text }

    /** O texto para compartilhar: título, depois o texto ou a lista com ☐/☑. */
    fun shareText(note: QuickNote): String = buildString {
        if (note.title.isNotBlank()) append(note.title.trim()).append("\n\n")
        if (note.isList) {
            append(orderedItems(note.items).filter { it.text.isNotBlank() }.joinToString("\n") {
                (if (it.indent > 0) "    " else "") + (if (it.checked) "☑ " else "☐ ") + it.text
            })
        } else append(note.text.trim())
    }.trim()
}

/** Leitura e escrita do JSON das notas rápidas (chaves em português, como os outros arquivos do app). */
object QuickJson {
    const val FORMAT = 1

    fun encode(d: QuickData): JSONObject = JSONObject()
        .put("formato", FORMAT)
        .put("notas", JSONArray().apply { d.notes.forEach { put(note(it)) } })
        .put("etiquetas", JSONArray().apply {
            d.labels.forEach { put(JSONObject().put("uuid", it.uuid).put("nome", it.name).put("lastModifiedAt", it.lastModifiedAt)) }
        })
        .put("lembretes", JSONArray().apply {
            d.reminders.forEach {
                put(JSONObject().put("uuid", it.uuid).put("nota", it.noteUuid).put("quando", it.at).put("repete", it.repeat.key)
                    .put("concluido", it.done).put("lastModifiedAt", it.lastModifiedAt))
            }
        })

    private fun note(n: QuickNote) = JSONObject()
        .put("uuid", n.uuid).put("titulo", n.title).put("texto", n.text).put("lista", n.isList)
        .put("itens", JSONArray().apply {
            n.items.forEach { put(JSONObject().put("uuid", it.uuid).put("texto", it.text).put("marcado", it.checked).put("recuo", it.indent).put("lastModifiedAt", it.lastModifiedAt)) }
        })
        .put("cor", n.color).put("fixada", n.pinned).put("arquivada", n.archived).put("lixeira", n.trashedAt)
        .put("etiquetas", JSONArray(n.labels)).put("criada", n.createdAt).put("lastModifiedAt", n.lastModifiedAt)

    /** Lê o JSON; entradas sem uuid ficam de fora, campos faltando ganham o padrão. */
    fun decode(o: JSONObject): QuickData {
        fun arr(name: String) = o.optJSONArray(name) ?: JSONArray()
        fun <T> each(a: JSONArray, f: (JSONObject) -> T?): List<T> = (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { runCatching { f(it) }.getOrNull() } }
        val notes = each(arr("notas")) { n ->
            val id = n.optString("uuid").takeIf { it.isNotEmpty() } ?: return@each null
            val mod = n.optLong("lastModifiedAt")
            QuickNote(
                uuid = id, title = n.optString("titulo"), text = n.optString("texto"), isList = n.optBoolean("lista"),
                items = each(n.optJSONArray("itens") ?: JSONArray()) { i ->
                    CheckItem(i.optString("uuid").ifEmpty { QuickLogic.newId() }, i.optString("texto"), i.optBoolean("marcado"), i.optInt("recuo").coerceIn(0, 1), i.optLong("lastModifiedAt", mod))
                },
                color = n.optString("cor"), pinned = n.optBoolean("fixada"), archived = n.optBoolean("arquivada"), trashedAt = n.optLong("lixeira"),
                labels = (n.optJSONArray("etiquetas") ?: JSONArray()).let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotEmpty() } },
                createdAt = n.optLong("criada", mod), lastModifiedAt = mod,
            )
        }
        val labels = each(arr("etiquetas")) { l ->
            val id = l.optString("uuid").takeIf { it.isNotEmpty() } ?: return@each null
            QuickLabel(id, l.optString("nome"), l.optLong("lastModifiedAt"))
        }
        val reminders = each(arr("lembretes")) { r ->
            val id = r.optString("uuid").takeIf { it.isNotEmpty() } ?: return@each null
            Reminder(id, r.optString("nota"), r.optLong("quando"), Repeat.of(r.optString("repete")), r.optBoolean("concluido"), r.optLong("lastModifiedAt"))
        }
        return QuickData(notes, labels, reminders)
    }
}
