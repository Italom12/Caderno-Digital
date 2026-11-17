package com.app.cadernodigital.ui.quick

import android.content.Context
import com.app.cadernodigital.core.quick.CheckItem
import com.app.cadernodigital.core.quick.QuickLabel
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.QuickNote
import com.app.cadernodigital.core.quick.Reminder
import com.app.cadernodigital.core.quick.Repeat
import com.app.cadernodigital.platform.QuickNotesStore
import com.app.cadernodigital.platform.QuickReminders

/** As mudanças nas notas rápidas, sempre com `lastModifiedAt` novo, gravadas pelo [QuickNotesStore]. */
object QuickActions {
    private fun now() = System.currentTimeMillis()

    fun create(ctx: Context, list: Boolean): QuickNote {
        val t = now()
        val n = QuickNote(
            uuid = QuickLogic.newId(), isList = list,
            items = if (list) listOf(CheckItem(QuickLogic.newId(), "", lastModifiedAt = t)) else emptyList(),
            createdAt = t, lastModifiedAt = t,
        )
        QuickNotesStore.update(ctx) { it.copy(notes = listOf(n) + it.notes) }
        return n
    }

    /** Muda a nota [uuid] com [f] (que não precisa mexer no `lastModifiedAt`). */
    fun edit(ctx: Context, uuid: String, f: (QuickNote) -> QuickNote) {
        val t = now()
        QuickNotesStore.update(ctx) { d -> d.copy(notes = d.notes.map { if (it.uuid == uuid) f(it).copy(lastModifiedAt = t) else it }) }
    }

    /** Apaga de vez (só depois de confirmar, ou uma nota recém-criada que ficou em branco). */
    fun deleteForever(ctx: Context, uuids: Set<String>) {
        val d = QuickNotesStore.load(ctx)
        d.reminders.filter { it.noteUuid in uuids }.forEach { QuickReminders.cancel(ctx, it.uuid) }
        QuickNotesStore.update(ctx) { q -> q.copy(notes = q.notes.filter { it.uuid !in uuids }, reminders = q.reminders.filter { it.noteUuid !in uuids }) }
    }

    fun trash(ctx: Context, uuid: String) = edit(ctx, uuid) { it.copy(trashedAt = now(), pinned = false) }

    fun restore(ctx: Context, uuid: String) {
        edit(ctx, uuid) { it.copy(trashedAt = 0L) }
        QuickNotesStore.load(ctx).reminderOf(uuid)?.let { QuickReminders.schedule(ctx, it) }
    }

    fun addLabel(ctx: Context, name: String): QuickLabel {
        val clean = name.trim()
        QuickNotesStore.load(ctx).labels.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.let { return it }
        val l = QuickLabel(QuickLogic.newId(), clean, now())
        QuickNotesStore.update(ctx) { it.copy(labels = it.labels + l) }
        return l
    }

    /** Marca o lembrete da nota (troca o que existia). Devolve se ficou no horário exato. */
    fun setReminder(ctx: Context, noteUuid: String, at: Long, repeat: Repeat): Boolean {
        val t = now()
        val old = QuickNotesStore.load(ctx).reminders.filter { it.noteUuid == noteUuid && !it.done }
        old.forEach { QuickReminders.cancel(ctx, it.uuid) }
        val r = Reminder(QuickLogic.newId(), noteUuid, at, repeat, lastModifiedAt = t)
        QuickNotesStore.update(ctx) { q ->
            q.copy(reminders = q.reminders.map { if (it.noteUuid == noteUuid && !it.done) it.copy(done = true, lastModifiedAt = t) else it } + r)
        }
        return QuickReminders.schedule(ctx, r)
    }

    /** Cancela os lembretes [ids] (ficam guardados como concluídos, para a junção de backups não trazê-los de volta). */
    fun cancelReminders(ctx: Context, ids: Set<String>) {
        val t = now()
        ids.forEach { QuickReminders.cancel(ctx, it) }
        QuickNotesStore.update(ctx) { q -> q.copy(reminders = q.reminders.map { if (it.uuid in ids && !it.done) it.copy(done = true, lastModifiedAt = t) else it }) }
    }

    /** Adia os lembretes [ids] em [deltaMs] a partir do horário marcado (ou de agora, se já passou). */
    fun snooze(ctx: Context, ids: Set<String>, deltaMs: Long) {
        val t = now()
        QuickNotesStore.update(ctx) { q ->
            q.copy(reminders = q.reminders.map { if (it.uuid in ids && !it.done) it.copy(at = maxOf(it.at, t) + deltaMs, lastModifiedAt = t) else it })
        }
        QuickNotesStore.load(ctx).reminders.filter { it.uuid in ids }.forEach { QuickReminders.schedule(ctx, it) }
    }
}
