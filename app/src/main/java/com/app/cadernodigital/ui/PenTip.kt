package com.app.cadernodigital.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset

/**
 * Onde a ponta da caneta esteve por último (tocando ou pairando), em pixels da janela. O menu
 * circular abre ali. Atualizado pela atividade a cada evento da caneta.
 */
object PenTip {
    var position by mutableStateOf<Offset?>(null)
        private set

    /** Se a caneta está encostada na tela agora (a bolinha de atalhos fica transparente). */
    var touching by mutableStateOf(false)
        private set

    fun update(ev: android.view.MotionEvent) {
        if (ev.pointerCount == 0) return
        val t = ev.getToolType(0)
        if (t != android.view.MotionEvent.TOOL_TYPE_STYLUS && t != android.view.MotionEvent.TOOL_TYPE_ERASER) return
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_MOVE -> touching = true
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> touching = false
        }
        position = Offset(ev.rawX, ev.rawY)
    }
}
