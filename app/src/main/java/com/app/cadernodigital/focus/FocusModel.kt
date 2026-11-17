package com.app.cadernodigital.focus

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Uma sessão de foco terminada, guardada no histórico. */
data class FocusSession(
    val uuid: String = UUID.randomUUID().toString(),
    val lastModifiedAt: Long,
    /** Quando começou (epoch ms). */
    val startedAt: Long,
    /** Tempo de foco de fato (sem as pausas). */
    val durationMs: Long,
    val mode: FocusMode,
    val noteUri: String? = null,
    val noteName: String? = null,
    val task: String? = null,
    /** Chegou ao fim (e não foi parada ou pulada antes). */
    val completed: Boolean = true,
)

/** Uma tarefa simples, com a estimativa de ciclos (🍅) e quantos já foram feitos. */
data class FocusTask(
    val uuid: String = UUID.randomUUID().toString(),
    val lastModifiedAt: Long,
    val title: String,
    val estimate: Int = 1,
    val done: Int = 0,
    val finished: Boolean = false,
)

/** A que a sessão em andamento está ligada. */
data class FocusLink(
    val noteUri: String? = null,
    val noteName: String? = null,
    val taskId: String? = null,
    val taskTitle: String? = null,
)

/** As escolhas da tela de Foco. */
data class FocusSettings(
    val mode: FocusMode = FocusMode.POMODORO,
    val config: PomodoroConfig = PomodoroConfig(),
    val timerMin: Int = 10,
    val autoStart: Boolean = false,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val dnd: Boolean = false,
    val suggestBreak: Boolean = true,
    val linkNote: Boolean = true,
)

/** Leitura e escrita dos dados do Foco em JSON (nomes em português, como o resto do app). */
object FocusCodec {
    fun session(s: FocusSession): JSONObject = JSONObject()
        .put("uuid", s.uuid).put("lastModifiedAt", s.lastModifiedAt).put("inicio", s.startedAt)
        .put("duracao", s.durationMs).put("modo", s.mode.id).put("concluida", s.completed)
        .apply {
            s.noteUri?.let { put("notaUri", it) }
            s.noteName?.let { put("nota", it) }
            s.task?.let { put("tarefa", it) }
        }

    fun session(o: JSONObject): FocusSession = FocusSession(
        uuid = o.optString("uuid").ifEmpty { UUID.randomUUID().toString() },
        lastModifiedAt = o.optLong("lastModifiedAt"),
        startedAt = o.optLong("inicio"),
        durationMs = o.optLong("duracao"),
        mode = FocusMode.of(o.optString("modo")),
        noteUri = o.optString("notaUri").ifEmpty { null },
        noteName = o.optString("nota").ifEmpty { null },
        task = o.optString("tarefa").ifEmpty { null },
        completed = o.optBoolean("concluida", true),
    )

    fun sessions(list: List<FocusSession>): String = JSONArray().apply { list.forEach { put(session(it)) } }.toString()

    fun sessions(text: String?): List<FocusSession> {
        if (text.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i -> runCatching { session(arr.getJSONObject(i)) }.getOrNull() }
    }

    fun tasks(list: List<FocusTask>): String = JSONArray().apply {
        list.forEach {
            put(
                JSONObject().put("uuid", it.uuid).put("lastModifiedAt", it.lastModifiedAt).put("titulo", it.title)
                    .put("estimativa", it.estimate).put("feitos", it.done).put("terminada", it.finished),
            )
        }
    }.toString()

    fun tasks(text: String?): List<FocusTask> {
        if (text.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching {
                val o = arr.getJSONObject(i)
                FocusTask(
                    o.optString("uuid").ifEmpty { UUID.randomUUID().toString() }, o.optLong("lastModifiedAt"),
                    o.getString("titulo"), o.optInt("estimativa", 1), o.optInt("feitos"), o.optBoolean("terminada"),
                )
            }.getOrNull()
        }
    }

    fun settings(s: FocusSettings): String = JSONObject()
        .put("modo", s.mode.id).put("foco", s.config.focusMin).put("pausaCurta", s.config.shortMin)
        .put("pausaLonga", s.config.longMin).put("ciclos", s.config.cyclesBeforeLong).put("temporizador", s.timerMin)
        .put("auto", s.autoStart).put("som", s.sound).put("vibrar", s.vibrate).put("naoPerturbe", s.dnd)
        .put("sugerirPausa", s.suggestBreak).put("ligarNota", s.linkNote).toString()

    fun settings(text: String?): FocusSettings {
        val o = text?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return FocusSettings()
        val d = FocusSettings()
        return FocusSettings(
            mode = FocusMode.of(o.optString("modo")),
            config = PomodoroConfig(
                o.optInt("foco", d.config.focusMin), o.optInt("pausaCurta", d.config.shortMin),
                o.optInt("pausaLonga", d.config.longMin), o.optInt("ciclos", d.config.cyclesBeforeLong),
            ).clamped(),
            timerMin = o.optInt("temporizador", d.timerMin).coerceIn(1, 600),
            autoStart = o.optBoolean("auto", d.autoStart),
            sound = o.optBoolean("som", d.sound),
            vibrate = o.optBoolean("vibrar", d.vibrate),
            dnd = o.optBoolean("naoPerturbe", d.dnd),
            suggestBreak = o.optBoolean("sugerirPausa", d.suggestBreak),
            linkNote = o.optBoolean("ligarNota", d.linkNote),
        )
    }

    /** A sessão em andamento, para continuar de onde estava se o app for fechado. */
    fun active(run: FocusRun, link: FocusLink): String = JSONObject()
        .put("modo", run.mode.id).put("fase", run.phase.id).put("ciclo", run.cycle).put("focos", run.focusDone)
        .put("duracao", run.durationMs).put("acumulado", run.accumulatedMs)
        .put("sugeriu", run.breakSuggested)
        .put("voltas", JSONArray().apply { run.laps.forEach { put(it) } })
        .apply {
            run.resumedAt?.let { put("retomadaEm", it) }
            run.phaseStartedAt?.let { put("faseInicio", it) }
            link.noteUri?.let { put("notaUri", it) }
            link.noteName?.let { put("nota", it) }
            link.taskId?.let { put("tarefaId", it) }
            link.taskTitle?.let { put("tarefa", it) }
        }.toString()

    fun active(text: String?): Pair<FocusRun, FocusLink>? {
        val o = text?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        return runCatching {
            val laps = o.optJSONArray("voltas")
            FocusRun(
                mode = FocusMode.of(o.optString("modo")),
                phase = FocusPhase.of(o.optString("fase")),
                cycle = o.optInt("ciclo"),
                focusDone = o.optInt("focos"),
                durationMs = o.optLong("duracao"),
                accumulatedMs = o.optLong("acumulado"),
                resumedAt = if (o.has("retomadaEm")) o.getLong("retomadaEm") else null,
                phaseStartedAt = if (o.has("faseInicio")) o.getLong("faseInicio") else null,
                laps = laps?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList(),
                breakSuggested = o.optBoolean("sugeriu"),
            ) to FocusLink(
                o.optString("notaUri").ifEmpty { null }, o.optString("nota").ifEmpty { null },
                o.optString("tarefaId").ifEmpty { null }, o.optString("tarefa").ifEmpty { null },
            )
        }.getOrNull()
    }
}
