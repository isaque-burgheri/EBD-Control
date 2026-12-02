package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SalvarChamadaCompletaTest : BaseBancoTest() {

    private val domingo = LocalDate.of(2026, 11, 29).toMillis()

    @Test
    fun gravaChamadaPresencasEVisitantesDeUmaVez() = runBlocking {
        val c = Celular()
        val classe = c.repo.salvarClasse(Classe(nome = "Classe Teste"))
        val a1 = c.repo.salvarAluno(Aluno(classeId = classe, nome = "Pessoa 1"))
        val a2 = c.repo.salvarAluno(Aluno(classeId = classe, nome = "Pessoa 2"))

        c.repo.salvarChamadaCompleta(
            Chamada(classeId = classe, data = domingo, licao = 4, oferta = 10.0, visitantes = 2),
            listOf(Presenca(chamadaId = 0, alunoId = a1, presente = true), Presenca(chamadaId = 0, alunoId = a2)),
            listOf(Visitante(nome = "Visita 1", data = domingo, classeId = classe),
                Visitante(nome = "Visita 2", telefone = "000", data = domingo, classeId = classe))
        )

        assertEquals(1, c.db.chamadaDao().todosIncl().size)
        assertEquals(2, c.db.presencaDao().todosIncl().size)
        assertEquals(1, c.db.presencaDao().todosIncl().count { it.presente })
        assertEquals(setOf("Visita 1", "Visita 2"), c.db.visitanteDao().todosIncl().map { it.nome }.toSet())
    }

    @Test
    fun salvarDeNovoNoMesmoDiaAtualizaEmVezDeDuplicar() = runBlocking {
        val c = Celular()
        val classe = c.repo.salvarClasse(Classe(nome = "Classe Teste"))
        val a1 = c.repo.salvarAluno(Aluno(classeId = classe, nome = "Pessoa 1"))
        val chamada = Chamada(classeId = classe, data = domingo)

        c.repo.salvarChamadaCompleta(chamada, listOf(Presenca(chamadaId = 0, alunoId = a1, presente = false)), emptyList())
        c.repo.salvarChamadaCompleta(chamada, listOf(Presenca(chamadaId = 0, alunoId = a1, presente = true)), emptyList())

        assertEquals(1, c.db.chamadaDao().todosIncl().size)
        assertEquals(true, c.db.presencaDao().todosIncl().single().presente)
    }
}
