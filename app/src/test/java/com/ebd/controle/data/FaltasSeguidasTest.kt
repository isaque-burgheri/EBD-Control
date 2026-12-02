package com.ebd.controle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaltasSeguidasTest {
    private val classe = Classe(id = 1, nome = "Classe Teste")
    private fun aluno(id: Long, nome: String = "Pessoa $id", ativo: Boolean = true, deleted: Boolean? = null) =
        Aluno(id = id, classeId = 1, nome = nome, ativo = ativo, deleted = deleted)

    /** Uma chamada por "domingo" (1 = o mais antigo). */
    private fun domingos(n: Int) = (1..n).map { Chamada(id = it.toLong(), classeId = 1, data = it * 1000L) }

    /** Presenças do aluno: o item i é o domingo i+1 (true = presente, false = faltou, null = sem registro). */
    private fun registro(alunoId: Long, vararg padrao: Boolean?) = padrao.mapIndexedNotNull { i, v ->
        v?.let { Presenca(id = alunoId * 100 + i, chamadaId = i + 1L, alunoId = alunoId, presente = it) }
    }

    private fun faltas(alunos: List<Aluno>, chamadas: List<Chamada>, presencas: List<Presenca>, minimo: Int = 5) =
        membrosComFaltasSeguidas(alunos, listOf(classe), chamadas, presencas, minimo)

    @Test fun cincoFaltasSeguidasAcendemOAlerta() {
        val r = faltas(listOf(aluno(1)), domingos(6), registro(1, true, false, false, false, false, false))
        assertEquals(5, r.single().faltas)
    }

    @Test fun quatroFaltasNaoAcendem() {
        assertTrue(faltas(listOf(aluno(1)), domingos(6), registro(1, true, true, false, false, false, false)).isEmpty())
    }

    @Test fun umaPresencaNoMeioZeraAContagem() {
        // As 4 mais recentes são faltas; antes delas veio; antes disso faltou de novo: valem só as 4.
        assertTrue(faltas(listOf(aluno(1)), domingos(7), registro(1, false, false, true, false, false, false, false)).isEmpty())
    }

    @Test fun presencaNaChamadaMaisRecenteLimpaTudo() {
        assertTrue(faltas(listOf(aluno(1)), domingos(6), registro(1, false, false, false, false, false, true)).isEmpty())
    }

    @Test fun chamadaSemRegistroDoMembroNaoContaENaoInterrompe() {
        // O membro só foi cadastrado no domingo 3: os dois primeiros não têm linha dele.
        val r = faltas(listOf(aluno(1)), domingos(7), registro(1, null, null, false, false, false, false, false))
        assertEquals(5, r.single().faltas)
    }

    @Test fun membroInativoOuExcluidoNaoApareceMesmoComFaltas() {
        val alunos = listOf(aluno(1, ativo = false), aluno(2, deleted = true), aluno(3))
        val presencas = (1L..3L).flatMap { registro(it, false, false, false, false, false) }
        assertEquals(listOf(3L), faltas(alunos, domingos(5), presencas).map { it.alunoId })
    }

    @Test fun chamadaExcluidaNaoExisteParaARegra() {
        val chamadas = domingos(6).map { if (it.id == 6L) it.copy(deleted = true) else it }
        // O domingo 6 (excluído) tinha presença; sem ele, restam 5 faltas seguidas.
        val r = faltas(listOf(aluno(1)), chamadas, registro(1, false, false, false, false, false, true))
        assertEquals(5, r.single().faltas)
    }

    @Test fun contaSoAsChamadasDaPropriaClasse() {
        val outra = Chamada(id = 99, classeId = 2, data = 99_000L)   // mais recente, de outra classe
        val presencas = registro(1, false, false, false, false, false) + Presenca(chamadaId = 99, alunoId = 1, presente = true)
        assertEquals(5, faltas(listOf(aluno(1)), domingos(5) + outra, presencas).single().faltas)
    }

    @Test fun ordemDoMaiorNumeroDeFaltasParaOMenor() {
        val alunos = listOf(aluno(1, "Bia"), aluno(2, "Ana"), aluno(3, "Cid"))
        val presencas = registro(1, false, false, false, false, false, false) +   // 6
            registro(2, true, false, false, false, false, false) +                // 5
            registro(3, false, false, false, false, false, false)                 // 6
        assertEquals(listOf("Bia", "Cid", "Ana"), faltas(alunos, domingos(6), presencas).map { it.nome })
    }
}
