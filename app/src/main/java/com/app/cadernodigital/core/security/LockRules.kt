package com.app.cadernodigital.core.security

import com.app.cadernodigital.core.util.DocKeys
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Quando o app volta a pedir o desbloqueio. [timeoutMinutes] é o tempo em segundo plano tolerado:
 * 0 bloqueia toda vez que o app sai da tela, [NEVER_AFTER_START] só bloqueia ao abrir o app do zero.
 */
object LockTimer {
    const val NEVER_AFTER_START = -1

    /** As opções oferecidas nas configurações, em minutos. */
    val CHOICES = listOf(0, 1, 5, 15, 30, NEVER_AFTER_START)

    /**
     * Se o app deve estar bloqueado agora: [backgroundSince] é quando ele saiu da tela (null se nunca saiu
     * desde que abriu) e [now] o relógio atual. Um relógio que andou para trás conta como tempo esgotado.
     */
    fun shouldLock(backgroundSince: Long?, now: Long, timeoutMinutes: Int): Boolean {
        if (backgroundSince == null) return false
        if (timeoutMinutes == NEVER_AFTER_START) return false
        if (timeoutMinutes <= 0) return true
        val away = now - backgroundSince
        if (away < 0) return true
        return away >= timeoutMinutes * 60_000L
    }
}

/**
 * O PIN do app, guardado só como hash PBKDF2 com sal aleatório (nunca o número em si).
 * O texto guardado tem a forma "pbkdf2-sha256$iterações$sal$hash", com sal e hash em Base64.
 */
object PinHash {
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 12

    /** Se [pin] serve como PIN: só dígitos, de [MIN_LENGTH] a [MAX_LENGTH]. */
    fun isValid(pin: String): Boolean = pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }

    fun create(pin: String, salt: ByteArray = newSalt(), iterations: Int = ITERATIONS): String {
        val hash = derive(pin, salt, iterations)
        val b64 = Base64.getEncoder()
        return "pbkdf2-sha256\$$iterations\$${b64.encodeToString(salt)}\$${b64.encodeToString(hash)}"
    }

    /** Se [pin] confere com o [stored] criado por [create]. A comparação leva o mesmo tempo para qualquer PIN. */
    fun verify(pin: String, stored: String?): Boolean {
        val parts = stored?.split('$') ?: return false
        if (parts.size != 4 || parts[0] != "pbkdf2-sha256") return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return false
        val dec = Base64.getDecoder()
        val salt = runCatching { dec.decode(parts[2]) }.getOrNull() ?: return false
        val want = runCatching { dec.decode(parts[3]) }.getOrNull() ?: return false
        return MessageDigest.isEqual(derive(pin, salt, iterations), want)
    }

    fun newSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/** Uma nota ou pasta bloqueada. [key] é a identidade do documento ("autoridade|id"), igual à dos outros índices do app. */
data class LockedItem(
    val uuid: String,
    val key: String,
    val name: String,
    val folder: Boolean,
    val lastModifiedAt: Long,
)

object LockedItems {
    /** O item que cobre [key]: o próprio, ou a pasta onde ele está (em qualquer nível). */
    fun coveringItem(items: List<LockedItem>, key: String): LockedItem? =
        items.firstOrNull { it.key == key } ?: items.firstOrNull { it.folder && DocKeys.within(key, it.key) }

    fun isCovered(items: List<LockedItem>, key: String): Boolean = coveringItem(items, key) != null

    /** [items] com [key] bloqueado (sem repetir); o que já estava fica como estava. */
    fun add(items: List<LockedItem>, key: String, name: String, folder: Boolean, now: Long, uuid: String): List<LockedItem> =
        if (items.any { it.key == key }) items else items + LockedItem(uuid, key, name, folder, now)

    fun remove(items: List<LockedItem>, key: String): List<LockedItem> = items.filterNot { it.key == key }
}
