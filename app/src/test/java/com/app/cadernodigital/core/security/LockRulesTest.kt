package com.app.cadernodigital.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockRulesTest {

    @Test
    fun pinHashVerifiesOnlyTheRightPin() {
        val stored = PinHash.create("1234", iterations = 1000)
        assertTrue(PinHash.verify("1234", stored))
        assertFalse(PinHash.verify("1235", stored))
        assertFalse(PinHash.verify("", stored))
        assertFalse(stored.contains("1234"))
    }

    @Test
    fun samePinGetsADifferentSalt() {
        val a = PinHash.create("4321", iterations = 1000)
        val b = PinHash.create("4321", iterations = 1000)
        assertNotEquals(a, b)
        assertTrue(PinHash.verify("4321", a) && PinHash.verify("4321", b))
    }

    @Test
    fun brokenStoredValueNeverMatches() {
        assertFalse(PinHash.verify("1234", null))
        assertFalse(PinHash.verify("1234", "texto qualquer"))
        assertFalse(PinHash.verify("1234", "pbkdf2-sha256\$0\$AA==\$AA=="))
    }

    @Test
    fun pinRules() {
        assertTrue(PinHash.isValid("0000"))
        assertFalse(PinHash.isValid("123"))
        assertFalse(PinHash.isValid("12a4"))
        assertFalse(PinHash.isValid("1234567890123"))
    }

    @Test
    fun lockAfterMinutes() {
        val t = 1_000_000L
        assertFalse(LockTimer.shouldLock(null, t, 5)) // nunca saiu da tela
        assertFalse(LockTimer.shouldLock(t, t + 4 * 60_000L, 5))
        assertTrue(LockTimer.shouldLock(t, t + 5 * 60_000L, 5))
        assertTrue(LockTimer.shouldLock(t, t + 1, 0)) // imediatamente
        assertFalse(LockTimer.shouldLock(t, t + 999 * 60_000L, LockTimer.NEVER_AFTER_START))
        assertTrue(LockTimer.shouldLock(t, t - 1, 5)) // relógio voltou: bloqueia
    }

    @Test
    fun folderLockCoversWhatIsInside() {
        val items = LockedItems.add(emptyList(), "auth|raiz/Escola", "Escola", true, 1L, "u1")
        assertTrue(LockedItems.isCovered(items, "auth|raiz/Escola/Mat/prova.xnote"))
        assertTrue(LockedItems.isCovered(items, "auth|raiz/Escola"))
        assertFalse(LockedItems.isCovered(items, "auth|raiz/Escolar.xnote"))
        assertEquals(1, LockedItems.add(items, "auth|raiz/Escola", "Escola", true, 2L, "u2").size)
        assertNull(LockedItems.coveringItem(LockedItems.remove(items, "auth|raiz/Escola"), "auth|raiz/Escola/a"))
    }

    @Test
    fun noteLockCoversOnlyItself() {
        val items = LockedItems.add(emptyList(), "auth|raiz/diario.xnote", "diario.xnote", false, 1L, "u1")
        assertTrue(LockedItems.isCovered(items, "auth|raiz/diario.xnote"))
        assertFalse(LockedItems.isCovered(items, "auth|raiz/diario.xnote/x"))
        assertEquals("u1", items.single().uuid)
        assertEquals(1L, items.single().lastModifiedAt)
    }
}
