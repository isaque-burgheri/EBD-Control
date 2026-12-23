package com.ebd.controle.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrequenciaRevistaTest {
    @Test
    fun trezeAulasExigemOnzePresencas() {
        assertTrue(elegivelRevistaPresente(presencas = 11, aulasValidas = 13))
        assertFalse(elegivelRevistaPresente(presencas = 10, aulasValidas = 13))
    }

    @Test
    fun ausenciaContaNormalmenteEPeriodoSemAulaNaoGeraElegibilidade() {
        assertFalse(elegivelRevistaPresente(presencas = 0, aulasValidas = 0))
        assertFalse(elegivelRevistaPresente(presencas = 8, aulasValidas = 10))
    }

    @Test
    fun professorRecebeRevistaMesmoSemFrequencia() {
        assertTrue(elegivelRevistaPresente(presencas = 0, aulasValidas = 0, professor = true))
    }
}
