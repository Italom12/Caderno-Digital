package com.app.cadernodigital.core.util

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/**
 * Importação de adesivos em lote a partir de um .zip: cada PNG, WebP, JPEG ou GIF dentro dele (em
 * qualquer pasta) vira um adesivo. Pastas ocultas do macOS e arquivos grandes demais são ignorados.
 */
object StickerZip {
    const val MAX_ENTRY = 8L shl 20
    const val MAX_ENTRIES = 500
    private val EXT = setOf("png", "webp", "jpg", "jpeg", "gif")

    fun isZip(bytes: ByteArray) = bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() &&
        bytes[2].toInt() == 3 && bytes[3].toInt() == 4

    fun isImageName(name: String): Boolean {
        val base = name.substringAfterLast('/')
        if (base.startsWith(".") || name.contains("__MACOSX")) return false
        return base.substringAfterLast('.', "").lowercase() in EXT
    }

    /** Entrega cada imagem do zip a [onImage]; devolve quantas entregou. */
    fun extract(bytes: ByteArray, onImage: (ByteArray) -> Unit): Int {
        var n = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (n < MAX_ENTRIES) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory || !isImageName(e.name)) continue
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(32 * 1024)
                var total = 0L
                var tooBig = false
                while (true) {
                    val r = zip.read(buf)
                    if (r < 0) break
                    total += r
                    if (total > MAX_ENTRY) { tooBig = true; break }
                    out.write(buf, 0, r)
                }
                if (!tooBig && total > 0) { onImage(out.toByteArray()); n++ }
            }
        }
        return n
    }
}
