package com.app.cadernodigital.ui.quick

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** O que a tela de notas rápidas deve mostrar; vive fora das telas para a notificação e a aba Notas pedirem. */
object QuickNav {
    const val NEW_TEXT = "nova:texto"
    const val NEW_LIST = "nova:lista"

    /** A tela cheia das notas rápidas está aberta? */
    var visible by mutableStateOf(false)
        private set

    /** Uma nota a abrir assim que a tela aparecer (uuid), ou [NEW_TEXT]/[NEW_LIST] para criar. */
    var pending by mutableStateOf<String?>(null)

    fun showAll() { visible = true }

    fun openNote(uuid: String) { pending = uuid; visible = true }

    fun create(list: Boolean) { pending = if (list) NEW_LIST else NEW_TEXT; visible = true }

    fun close() { visible = false; pending = null }
}
