package com.app.cadernodigital.focus

import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.app.cadernodigital.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * O cronômetro de foco do app inteiro: um só, acessível de qualquer tela (a tela de Foco, a pílula
 * dentro da nota, a bolinha de atalhos, o Perfil e a notificação). Guarda a sessão em andamento,
 * as opções, as tarefas e o histórico no aparelho, e avisa no fim de cada fase.
 */
object FocusTimer {
    private const val PREFS = "caderno_foco"
    private const val KEY_SETTINGS = "opcoes"
    private const val KEY_TASKS = "tarefas"
    private const val KEY_ACTIVE = "ativa"
    private const val KEY_SELECTED_TASK = "tarefaEscolhida"
    private const val KEY_PILL_X = "pilulaX"
    private const val KEY_PILL_Y = "pilulaY"
    private const val HISTORY_FILE = "foco/sessoes.json"

    /** Sessões mais curtas que isto (parar logo depois de começar) não entram no histórico. */
    const val MIN_RECORD_MS = 60_000L

    /** A tela de Foco está aberta (por cima de tudo). */
    var screenOpen by mutableStateOf(false)

    var run by mutableStateOf<FocusRun?>(null)
        private set

    /** O "agora" da tela, atualizado algumas vezes por segundo enquanto o tempo corre. */
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set

    var settings by mutableStateOf(FocusSettings())
        private set

    /** A nota e a tarefa da sessão em andamento. */
    var link by mutableStateOf(FocusLink())
        private set

    var tasks by mutableStateOf<List<FocusTask>>(emptyList())
        private set

    var sessions by mutableStateOf<List<FocusSession>>(emptyList())
        private set

    var selectedTaskId by mutableStateOf<String?>(null)
        private set

    /** A nota aberta agora (uri, nome), ou null: a sessão nova fica ligada a ela. */
    var noteHint by mutableStateOf<Pair<String, String>?>(null)

    /** O convite de pausa do cronômetro livre foi fechado (só nesta execução do app). */
    private var breakDismissed by mutableStateOf(false)

    /** O cronômetro livre passou do tempo sugerido: a tela mostra o convite para uma pausa. */
    val suggestingBreak: Boolean get() = !breakDismissed && run?.let { it.mode == FocusMode.LIVRE && it.breakSuggested } == true

    private var app: Context? = null
    private val scope = MainScope()
    private var ticker: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    fun open() { screenOpen = true }
    fun close() { screenOpen = false }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Carrega tudo do aparelho na primeira vez; uma sessão que estava correndo continua (e alcança o tempo perdido). */
    fun init(ctx: Context) {
        if (app != null) return
        val c = ctx.applicationContext
        app = c
        val p = prefs(c)
        settings = FocusCodec.settings(p.getString(KEY_SETTINGS, null))
        tasks = FocusCodec.tasks(p.getString(KEY_TASKS, null))
        selectedTaskId = p.getString(KEY_SELECTED_TASK, null)?.takeIf { id -> tasks.any { it.uuid == id } }
        sessions = runCatching { FocusCodec.sessions(File(c.filesDir, HISTORY_FILE).takeIf { it.exists() }?.readText()) }.getOrDefault(emptyList())
        FocusCodec.active(p.getString(KEY_ACTIVE, null))?.let { (r, l) ->
            run = r
            link = l
            now = System.currentTimeMillis()
            advance()
            if (run != null) {
                FocusService.start(c)
                if (run?.running == true) startTicker()
            }
        }
    }

    // ---- Ações -------------------------------------------------------------------------------

    /** Iniciar: cria a sessão (no modo escolhido) ou retoma a que está parada. */
    fun start() {
        val c = app ?: return
        val t = System.currentTimeMillis()
        val r = run ?: FocusEngine.create(settings.mode, settings.config, settings.timerMin * 60_000L).also {
            val task = tasks.firstOrNull { it.uuid == selectedTaskId && !it.finished }
            val note = if (settings.linkNote) noteHint else null
            link = FocusLink(note?.first, note?.second, task?.uuid, task?.title)
        }
        val fresh = run == null
        run = FocusEngine.start(r, t)
        now = t
        afterChange()
        if (fresh) FocusService.start(c)
        startTicker()
    }

    fun resume() = start()

    fun pause() {
        val r = run ?: return
        run = FocusEngine.pause(r, System.currentTimeMillis())
        afterChange()
    }

    /** Parar: guarda o foco feito até aqui no histórico e encerra a sessão. */
    fun stop() {
        val c = app ?: return
        val r = run ?: return
        val t = System.currentTimeMillis()
        if (r.isFocus) record(r, r.elapsed(t), completed = false)
        run = null
        link = FocusLink()
        breakDismissed = false
        ticker?.cancel()
        releaseWake()
        FocusAlerts.dnd(c, false)
        prefs(c).edit().remove(KEY_ACTIVE).apply()
        FocusService.stop(c)
    }

    /** Pular para a fase seguinte do Pomodoro (o foco pulado entra no histórico, mas não conta como concluído). */
    fun skip() {
        val r = run ?: return
        if (r.mode != FocusMode.POMODORO) return
        val t = System.currentTimeMillis()
        if (r.isFocus) record(r, r.elapsed(t), completed = false)
        run = FocusEngine.next(r, settings.config, t, autoStart = true, completed = false)
        now = t
        afterChange()
        startTicker()
    }

    fun lap() {
        val r = run ?: return
        run = FocusEngine.lap(r, System.currentTimeMillis())
        persist()
    }

    /** Fecha o convite de pausa do cronômetro livre. */
    fun dismissBreak() { breakDismissed = true }

    /** Tira a nota da sessão em andamento. */
    fun unlinkNote() {
        link = link.copy(noteUri = null, noteName = null)
        persist()
        app?.let { FocusService.update(it) }
    }

    fun updateSettings(s: FocusSettings) {
        val c = app ?: return
        val old = settings
        settings = s.copy(config = s.config.clamped(), timerMin = s.timerMin.coerceIn(1, 600))
        prefs(c).edit().putString(KEY_SETTINGS, FocusCodec.settings(settings)).apply()
        // Mudar os tempos do Pomodoro vale já para a fase que ainda não começou.
        val r = run
        if (r != null && !r.started && r.mode == FocusMode.POMODORO && old.config != settings.config) {
            run = r.copy(durationMs = settings.config.msOf(r.phase))
            persist()
        }
        // Desligou o "Não perturbe" no meio do foco: devolve como estava.
        if (old.dnd && !settings.dnd) FocusAlerts.dnd(c, false)
        if (!old.dnd && settings.dnd && run?.let { it.running && it.isFocus } == true) FocusAlerts.dnd(c, true)
    }

    // ---- Tarefas -----------------------------------------------------------------------------

    fun addTask(title: String, estimate: Int) {
        val t = title.trim()
        if (t.isEmpty()) return
        val task = FocusTask(lastModifiedAt = System.currentTimeMillis(), title = t, estimate = estimate.coerceIn(1, 20))
        tasks = tasks + task
        selectTask(task.uuid)
        saveTasks()
    }

    fun selectTask(id: String?) {
        selectedTaskId = id
        app?.let { prefs(it).edit().putString(KEY_SELECTED_TASK, id).apply() }
    }

    fun toggleTaskFinished(id: String) {
        tasks = tasks.map { if (it.uuid == id) it.copy(finished = !it.finished, lastModifiedAt = System.currentTimeMillis()) else it }
        if (tasks.firstOrNull { it.uuid == id }?.finished == true && selectedTaskId == id) selectTask(null)
        saveTasks()
    }

    /** Apaga a tarefa (a tela pede confirmação antes). O histórico das sessões dela fica. */
    fun deleteTask(id: String) {
        tasks = tasks.filterNot { it.uuid == id }
        if (selectedTaskId == id) selectTask(null)
        saveTasks()
    }

    private fun saveTasks() {
        app?.let { prefs(it).edit().putString(KEY_TASKS, FocusCodec.tasks(tasks)).apply() }
    }

    // ---- Pílula dentro da nota ---------------------------------------------------------------

    fun pillSpot(ctx: Context): Pair<Float, Float> = prefs(ctx).let { it.getFloat(KEY_PILL_X, 0.5f) to it.getFloat(KEY_PILL_Y, 0.06f) }

    fun savePillSpot(ctx: Context, x: Float, y: Float) {
        prefs(ctx).edit().putFloat(KEY_PILL_X, x).putFloat(KEY_PILL_Y, y).apply()
    }

    // ---- Histórico ---------------------------------------------------------------------------

    private fun record(r: FocusRun, ms: Long, completed: Boolean) {
        val c = app ?: return
        if (ms < MIN_RECORD_MS) return
        val t = System.currentTimeMillis()
        val s = FocusSession(
            lastModifiedAt = t,
            startedAt = r.phaseStartedAt ?: (t - ms),
            durationMs = ms,
            mode = r.mode,
            noteUri = link.noteUri,
            noteName = link.noteName,
            task = link.taskTitle,
            completed = completed,
        )
        sessions = sessions + s
        runCatching {
            val f = File(c.filesDir, HISTORY_FILE)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(FocusCodec.sessions(sessions))
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    /** Um foco de Pomodoro concluído soma um 🍅 na tarefa ligada. */
    private fun countTomato() {
        val id = link.taskId ?: return
        tasks = tasks.map { if (it.uuid == id) it.copy(done = it.done + 1, lastModifiedAt = System.currentTimeMillis()) else it }
        saveTasks()
    }

    // ---- Tempo -------------------------------------------------------------------------------

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                now = System.currentTimeMillis()
                advance()
                val r = run ?: break
                if (!r.running) break
                delay(250)
            }
        }
    }

    /** Fecha as fases que terminaram (registra, avisa, passa para a próxima) e confere a pausa sugerida. */
    private fun advance() {
        val c = app ?: return
        val r = run ?: return
        val t = System.currentTimeMillis()
        if (r.mode == FocusMode.LIVRE) {
            if (settings.suggestBreak && r.running && !r.breakSuggested && r.elapsed(t) >= FocusEngine.SUGGEST_BREAK_MS) {
                run = r.copy(breakSuggested = true)
                breakDismissed = false
                persist()
                FocusAlerts.phaseEnded(c, settings, c.getString(R.string.focus_alert_suggest_title), c.getString(R.string.focus_alert_suggest_text))
            }
            return
        }
        val adv = FocusEngine.catchUp(r, settings.config, t, settings.autoStart)
        if (adv.ended.isEmpty()) return
        adv.ended.forEach { e ->
            if (e.run.isFocus) {
                record(e.run, e.run.durationMs, completed = true)
                if (e.run.mode == FocusMode.POMODORO) countTomato()
            }
        }
        val last = adv.ended.last().run
        val nextRun = adv.run
        run = nextRun
        if (nextRun == null) {
            // O temporizador acabou.
            FocusAlerts.dnd(c, false)
            FocusAlerts.phaseEnded(c, settings, c.getString(R.string.focus_alert_timer_title), c.getString(R.string.focus_alert_timer_text))
            link = FocusLink()
            ticker?.cancel()
            releaseWake()
            prefs(c).edit().remove(KEY_ACTIVE).apply()
            FocusService.stop(c)
            return
        }
        val (title, text) = when {
            last.isFocus && nextRun.phase == FocusPhase.PAUSA_LONGA -> R.string.focus_alert_focus_done to R.string.focus_alert_long_break
            last.isFocus -> R.string.focus_alert_focus_done to R.string.focus_alert_short_break
            else -> R.string.focus_alert_break_done to if (nextRun.running) R.string.focus_alert_back_running else R.string.focus_alert_back_waiting
        }
        afterChange() // devolve o "Não perturbe" na pausa antes de tocar o aviso
        FocusAlerts.phaseEnded(c, settings, c.getString(title), c.getString(text))
    }

    /** Depois de toda mudança: grava a sessão, ajusta o "Não perturbe", o despertar e a notificação. */
    private fun afterChange() {
        val c = app ?: return
        val r = run ?: return
        persist()
        val focusing = r.running && r.isFocus
        if (settings.dnd) FocusAlerts.dnd(c, focusing)
        if (!r.running) FocusAlerts.dnd(c, false)
        if (r.running && r.durationMs > 0) holdWake(c, r.remaining(System.currentTimeMillis())) else releaseWake()
        FocusService.update(c)
    }

    private fun persist() {
        val c = app ?: return
        val r = run ?: return
        prefs(c).edit().putString(KEY_ACTIVE, FocusCodec.active(r, link)).apply()
    }

    /**
     * Segura o processador acordado até o fim da fase (com folga), para o aviso tocar na hora mesmo
     * com a tela apagada. Some sozinho no tempo marcado, mesmo se algo der errado.
     */
    private fun holdWake(c: Context, ms: Long) {
        releaseWake()
        runCatching {
            val pm = c.getSystemService(PowerManager::class.java) ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CadernoDigital:foco").apply {
                setReferenceCounted(false)
                acquire(ms + 10_000)
            }
        }
    }

    private fun releaseWake() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
    }

    /** O título da fase, para a notificação e a tela. */
    fun phaseTitle(c: Context, r: FocusRun): String = when (r.mode) {
        FocusMode.LIVRE -> c.getString(R.string.focus_mode_free)
        FocusMode.TEMPORIZADOR -> c.getString(R.string.focus_mode_timer)
        FocusMode.POMODORO -> when (r.phase) {
            FocusPhase.FOCO -> c.getString(R.string.focus_phase_focus_n, r.cycle + 1, settings.config.cyclesBeforeLong)
            FocusPhase.PAUSA_CURTA -> c.getString(R.string.focus_phase_short)
            FocusPhase.PAUSA_LONGA -> c.getString(R.string.focus_phase_long)
        }
    }
}
