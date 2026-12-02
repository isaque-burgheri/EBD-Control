package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

/**
 * Dois celulares offline que abrem a chamada do mesmo domingo na mesma classe criavam duas
 * linhas (uid aleatório) e, com elas, presenças duplicadas depois da sincronização.
 */
class ChamadaDeterministicaTest : BaseBancoTest() {

    private val domingo = LocalDate.of(2026, 11, 29).toMillis()

    /** Celular que já sincronizou uma vez: conhece a classe c1 e o aluno a1. */
    private fun celularSincronizado(): Celular = runBlocking {
        Celular().also {
            it.repo.aplicarSync(daNuvem("classes" to listOf(classeNuvem()), "alunos" to listOf(alunoNuvem(100))))
        }
    }

    private suspend fun Celular.registrar(presente: Boolean, licao: Int = 0, alterados: Set<Long>? = null) {
        val classe = db.classeDao().porUid("c1")!!
        val aluno = db.alunoDao().porUid("a1")!!
        repo.salvarChamada(
            Chamada(classeId = classe.id, data = domingo, licao = licao),
            listOf(Presenca(chamadaId = 0, alunoId = aluno.id, presente = presente)),
            alunosAlterados = alterados
        )
    }

    @Test
    fun doisCelularesOfflineNoMesmoDiaViramUmaChamadaSo() = runBlocking {
        val a = celularSincronizado(); val b = celularSincronizado()
        a.registrar(presente = true, licao = 5)
        b.registrar(presente = false, licao = 7)

        a.repo.aplicarSync(b.repo.montarPayloadSync())
        b.repo.aplicarSync(a.repo.montarPayloadSync())

        for (c in listOf(a, b)) {
            assertEquals("chamadas", 1, c.db.chamadaDao().todosIncl().size)
            assertEquals("presenças", 1, c.db.presencaDao().todosIncl().size)
        }
        // E os dois convergem para o mesmo valor ("última alteração vence").
        assertEquals(a.db.chamadaDao().todosIncl().single().licao, b.db.chamadaDao().todosIncl().single().licao)
        assertEquals(a.db.presencaDao().todosIncl().single().presente, b.db.presencaDao().todosIncl().single().presente)
    }

    @Test
    fun chamadaExcluidaERefeitaReaproveitaALinhaEAsPresencas() = runBlocking {
        val c = celularSincronizado()
        c.registrar(presente = true)
        c.repo.deletarChamada(c.db.chamadaDao().todosIncl().single())

        // Refaz o mesmo dia; a tela não marcou ninguém como "alterado".
        c.registrar(presente = true, alterados = emptySet())

        val chamadas = c.db.chamadaDao().todosIncl()
        assertEquals(1, chamadas.size)
        assertFalse(chamadas.single().deleted == true)
        val presencas = c.db.presencaDao().todosIncl()
        assertEquals(1, presencas.size)
        assertFalse("presença ficou excluída", presencas.single().deleted == true)
    }

    @Test
    fun chamadaAntigaComUidAleatorioContinuaComOMesmoUid() = runBlocking {
        val c = celularSincronizado()
        val classe = c.db.classeDao().porUid("c1")!!
        c.db.chamadaDao().inserir(Chamada(classeId = classe.id, data = domingo, uid = "uid-antigo-aleatorio", updatedAt = 50, deleted = false))
        c.registrar(presente = true)
        assertEquals("uid-antigo-aleatorio", c.db.chamadaDao().todosIncl().single().uid)
    }
}
