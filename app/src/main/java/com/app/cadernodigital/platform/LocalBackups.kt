package com.app.cadernodigital.platform

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.app.cadernodigital.settings.SettingsRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Backups no próprio aparelho, em Documentos/Caderno Digital/backup (os [KEEP] mais recentes ficam,
 * os mais antigos saem). Abaixo do Android 10, na pasta do app no armazenamento externo.
 */
object LocalBackups {
    const val KEEP = 5
    private const val RELATIVE = "Documents/Caderno Digital/backup/"
    private const val PREFS = "caderno_backup"
    private const val KEY_LAST = "ultimo_local"
    private const val KEY_AUTO = "automatico_diario"
    private const val WORK = "backup-diario"
    private const val KEY_WEEKLY = "semanal"
    private const val KEY_DAY = "dia_da_semana"
    private const val KEY_HOUR = "hora"
    private const val KEY_MINUTE = "minuto"

    /** Quando o backup automático roda: todo dia ou uma vez por semana ([day] 1 = segunda … 7 = domingo), às [hour]:[minute]. */
    data class Plan(val weekly: Boolean = false, val day: Int = 7, val hour: Int = 2, val minute: Int = 0)

    /** Um backup só por vez (o manual e o automático nunca se sobrepõem, nem com uma restauração). */
    val lock = Mutex()

    class Entry(val uri: Uri, val name: String, val date: Long, val size: Long)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun lastBackup(ctx: Context): Long = prefs(ctx).getLong(KEY_LAST, 0L)
    fun autoEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO, true)

    fun setAuto(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_AUTO, on).apply()
        schedule(ctx, replace = true)
    }

    fun plan(ctx: Context): Plan = prefs(ctx).let {
        Plan(it.getBoolean(KEY_WEEKLY, false), it.getInt(KEY_DAY, 7), it.getInt(KEY_HOUR, 2), it.getInt(KEY_MINUTE, 0))
    }

    fun setPlan(ctx: Context, p: Plan) {
        prefs(ctx).edit().putBoolean(KEY_WEEKLY, p.weekly).putInt(KEY_DAY, p.day.coerceIn(1, 7))
            .putInt(KEY_HOUR, p.hour.coerceIn(0, 23)).putInt(KEY_MINUTE, p.minute.coerceIn(0, 59)).apply()
        schedule(ctx, replace = true)
    }

    /** Milissegundos de [now] até a próxima vez do [plan] (sempre no futuro). */
    fun delayUntilNext(plan: Plan, now: java.time.ZonedDateTime): Long {
        var next = now.withHour(plan.hour).withMinute(plan.minute).withSecond(0).withNano(0)
        if (plan.weekly) {
            val want = java.time.DayOfWeek.of(plan.day)
            next = next.with(java.time.temporal.TemporalAdjusters.nextOrSame(want))
            if (!next.isAfter(now)) next = next.plusWeeks(1)
        } else if (!next.isAfter(now)) next = next.plusDays(1)
        return java.time.Duration.between(now, next).toMillis()
    }

    /** O caminho mostrado para o usuário. */
    fun shownPath(): String = RELATIVE.trimEnd('/')

    private fun legacyDir(ctx: Context): File = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "backup").apply { mkdirs() }

    /** Os backups guardados, do mais novo ao mais antigo. IO. */
    fun list(ctx: Context): List<Entry> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return legacyDir(ctx).listFiles { f -> f.name.endsWith(".zip") }.orEmpty()
                .sortedByDescending { it.lastModified() }.map { Entry(Uri.fromFile(it), it.name, it.lastModified(), it.length()) }
        }
        val out = ArrayList<Entry>()
        val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val cols = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.SIZE)
        ctx.contentResolver.query(
            files, cols, "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0", arrayOf(RELATIVE),
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                out += Entry(android.content.ContentUris.withAppendedId(files, c.getLong(0)), c.getString(1), c.getLong(2) * 1000, c.getLong(3))
            }
        }
        return out
    }

    /** Faz um backup novo do caderno em [treeUri] e apaga os que passam de [KEEP]. IO. */
    suspend fun create(ctx: Context, treeUri: String, progress: (Int, Int) -> Unit = { _, _ -> }): Entry = lock.withLock {
        val name = "caderno-backup-" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date()) + ".zip"
        val entry = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val f = File(legacyDir(ctx), name)
            f.outputStream().use { NotebookBackup.write(ctx, treeUri, it, progress) }
            Entry(Uri.fromFile(f), name, f.lastModified(), f.length())
        } else {
            val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
                put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(files, values) ?: error("Não foi possível criar o arquivo de backup")
            try {
                ctx.contentResolver.openOutputStream(uri, "w")?.use { NotebookBackup.write(ctx, treeUri, it, progress) }
                    ?: error("Não foi possível gravar o backup")
                ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (t: Throwable) {
                // Um backup pela metade não pode ficar parecendo inteiro.
                runCatching { ctx.contentResolver.delete(uri, null, null) }
                throw t
            }
            list(ctx).firstOrNull { it.uri == uri } ?: Entry(uri, name, System.currentTimeMillis(), 0)
        }
        prefs(ctx).edit().putLong(KEY_LAST, System.currentTimeMillis()).apply()
        prune(ctx)
        entry
    }

    private fun prune(ctx: Context) {
        list(ctx).drop(KEEP).forEach { e ->
            runCatching {
                if (e.uri.scheme == "file") File(e.uri.path!!).delete() else ctx.contentResolver.delete(e.uri, null, null)
            }
        }
    }

    /**
     * Liga ou desliga o backup automático conforme as preferências: todo dia ou toda semana, a
     * partir do próximo horário escolhido. [replace] reagenda (depois de mudar o plano); sem ele,
     * um agendamento que já existe é mantido.
     */
    fun schedule(ctx: Context, replace: Boolean = false) {
        val wm = WorkManager.getInstance(ctx)
        if (!autoEnabled(ctx)) {
            wm.cancelUniqueWork(WORK)
            return
        }
        // O agendamento antigo (sem horário) é refeito uma vez com o plano.
        val refresh = replace || !prefs(ctx).getBoolean("plano_v1", false)
        prefs(ctx).edit().putBoolean("plano_v1", true).apply()
        val p = plan(ctx)
        val req = PeriodicWorkRequestBuilder<DailyBackupWorker>(if (p.weekly) 7L else 1L, TimeUnit.DAYS)
            .setInitialDelay(delayUntilNext(p, java.time.ZonedDateTime.now()), TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK, if (refresh) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

/** O backup automático de todo dia: usa a pasta do caderno escolhida no app. */
class DailyBackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val root = SettingsRepository(applicationContext).load().browseRoot ?: return Result.success()
        return runCatching { LocalBackups.create(applicationContext, root) }.fold({
            // Com o WebDAV ligado ao automático, o mesmo arquivo também vai para o servidor.
            com.app.cadernodigital.platform.webdav.WebDavBackup.afterAutoBackup(applicationContext, it)
            // E para o Google Drive, se ele estiver ligado ao automático (sem tela; pula se faltar permissão).
            com.app.cadernodigital.platform.cloud.DriveBackup.afterAutoBackup(applicationContext, it)
            Result.success()
        }, { Result.retry() })
    }
}
