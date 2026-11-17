package com.app.cadernodigital.ui.quick

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.app.cadernodigital.EditorActivity
import com.app.cadernodigital.platform.QuickReminders

/**
 * O toque na notificação de um lembrete: pede para a tela inicial abrir a nota rápida e traz o
 * app para a frente. Não mostra nada (tema sem janela) e fecha na hora.
 */
class QuickNoteOpenActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent?.getStringExtra(QuickReminders.EXTRA_NOTE)?.let { QuickNav.openNote(it) }
        startActivity(Intent(this, EditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
