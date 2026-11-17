package com.app.cadernodigital.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockBatchTest {

    @Test fun aCopiaGanhaOSufixoAntesDaExtensao() {
        assertEquals("Aula 3 (sem senha).pdf", UnlockBatch.outputName("Aula 3.PDF", "(sem senha)"))
        assertEquals("contrato (sem senha).pdf", UnlockBatch.outputName("contrato", "(sem senha)"))
    }

    @Test fun umNomeJaUsadoGanhaNumeroENadaESobrescrito() {
        val taken = setOf("A (sem senha).pdf", "a (sem senha) 2.pdf")
        assertEquals("A (sem senha) 3.pdf", UnlockBatch.unique("A (sem senha).pdf", taken))
        assertEquals("B.pdf", UnlockBatch.unique("B.pdf", taken))
    }

    @Test fun oRelatorioContaCadaResultado() {
        val r = listOf(UnlockResult.OK, UnlockResult.NOT_LOCKED, UnlockResult.WRONG_PASSWORD, UnlockResult.FAILED, UnlockResult.OK)
        assertEquals(Triple(3, 1, 1), UnlockBatch.summary(r))
        assertTrue(UnlockBatch.retryable(UnlockResult.WRONG_PASSWORD))
        assertFalse(UnlockBatch.retryable(UnlockResult.OK))
    }

    @Test fun reconhecePdfPeloTipoOuPeloNome() {
        assertTrue(UnlockBatch.isPdf("x.pdf", null))
        assertTrue(UnlockBatch.isPdf("x", "application/pdf"))
        assertFalse(UnlockBatch.isPdf("x.png", "image/png"))
    }
}
