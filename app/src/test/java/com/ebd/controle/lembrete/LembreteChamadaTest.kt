package com.ebd.controle.lembrete

import com.ebd.controle.data.Chamada
import com.ebd.controle.data.Classe
import com.ebd.controle.data.toMillis
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class LembreteChamadaTest {
    private val sp = ZoneId.of("America/Sao_Paulo")
    private fun em(dia: LocalDate, h: Int, m: Int) = dia.atTime(h, m).atZone(sp)
    private val domingo = LocalDate.of(2026, 11, 29)

    @Test fun domingoAntesDas1020DisparaNoMesmoDia() =
        assertEquals(em(domingo, 10, 20), LembreteChamada.proximoDisparo(em(domingo, 9, 0)))

    @Test fun domingoExatamenteAs1020JaPassou() =
        assertEquals(em(domingo.plusWeeks(1), 10, 20), LembreteChamada.proximoDisparo(em(domingo, 10, 20)))

    @Test fun domingoDepoisDas1020VaiParaOProximo() =
        assertEquals(em(domingo.plusWeeks(1), 10, 20), LembreteChamada.proximoDisparo(em(domingo, 11, 0)))

    @Test fun diaDeSemanaVaiParaODomingoSeguinte() {
        for (d in 1L..6L) {
            val r = LembreteChamada.proximoDisparo(em(domingo.plusDays(d), 8, 0))
            assertEquals(DayOfWeek.SUNDAY, r.dayOfWeek)
            assertEquals(em(domingo.plusWeeks(1), 10, 20), r)
        }
    }

    @Test fun sabadoANoiteVaiParaODiaSeguinte() =
        assertEquals(em(domingo, 10, 20), LembreteChamada.proximoDisparo(em(domingo.minusDays(1), 23, 59)))

    private val c1 = Classe(id = 1, nome = "Classe A")
    private val c2 = Classe(id = 2, nome = "Classe B")
    private fun chamada(classeId: Long, dia: LocalDate, deleted: Boolean? = null) =
        Chamada(classeId = classeId, data = dia.toMillis(), deleted = deleted)

    @Test fun listaSoAsClassesSemChamadaDeHoje() {
        val r = LembreteChamada.classesSemChamada(listOf(c1, c2), listOf(chamada(1, domingo)), domingo)
        assertEquals(listOf("Classe B"), r)
    }

    @Test fun chamadaDeOutroDiaNaoConta() {
        val r = LembreteChamada.classesSemChamada(listOf(c1), listOf(chamada(1, domingo.minusWeeks(1))), domingo)
        assertEquals(listOf("Classe A"), r)
    }

    @Test fun chamadaExcluidaNaoConta() {
        val r = LembreteChamada.classesSemChamada(listOf(c1), listOf(chamada(1, domingo, deleted = true)), domingo)
        assertEquals(listOf("Classe A"), r)
    }

    @Test fun todasFeitasNaoLembra() {
        val r = LembreteChamada.classesSemChamada(listOf(c1, c2), listOf(chamada(1, domingo), chamada(2, domingo)), domingo)
        assertEquals(emptyList<String>(), r)
    }

    @Test fun classeExcluidaNaoEntra() {
        assertEquals(emptyList<String>(), LembreteChamada.classesSemChamada(listOf(c1.copy(deleted = true)), emptyList(), domingo))
    }
}
