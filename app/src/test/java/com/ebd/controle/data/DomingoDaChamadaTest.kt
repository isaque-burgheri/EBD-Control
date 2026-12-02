package com.ebd.controle.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DomingoDaChamadaTest {
    private val domingo = LocalDate.of(2026, 11, 29)   // um domingo

    @Test fun domingoFicaNoProprioDia() = assertEquals(domingo.toMillis(), domingoDaChamada(domingo))

    @Test fun diasDaSemanaVoltamAoDomingoAnterior() {
        for (d in 1L..6L) assertEquals("+$d dias", domingo.toMillis(), domingoDaChamada(domingo.plusDays(d)))
    }

    @Test fun segundaDoMesSeguinteAtravessaOMes() =
        assertEquals(LocalDate.of(2026, 11, 29).toMillis(), domingoDaChamada(LocalDate.of(2026, 11, 30)))
}
