package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Regras de `aplicarSync`: quem vence e o que nunca pode ser apagado. */
class SyncMergeTest : BaseBancoTest() {

    private val nascimento = 500_000_000_000L

    /** Celular que já tem um aluno professor, com nascimento, carimbado em 200. */
    private fun celularComAluno() = Celular().also {
        runBlocking {
            it.repo.aplicarSync(daNuvem(
                "classes" to listOf(classeNuvem()),
                "alunos" to listOf(alunoNuvem(200, "professor" to 1, "dataNascimento" to nascimento))
            ))
        }
    }

    private suspend fun Celular.aplicarAluno(linha: JSONObject) =
        repo.aplicarSync(daNuvem("classes" to listOf(classeNuvem()), "alunos" to listOf(linha)))

    private suspend fun Celular.aluno() = db.alunoDao().porUid("a1")!!

    @Test
    fun carimboMaisAntigoNaoSobrescreve() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(199, "nome" to "Outro Nome"))
        assertEquals("Pessoa Teste", c.aluno().nome)
    }

    @Test
    fun carimboEmpatadoNaoSobrescreve() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(200, "nome" to "Outro Nome"))
        assertEquals("Pessoa Teste", c.aluno().nome)
    }

    @Test
    fun carimboMaisNovoSobrescreveSemDuplicar() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(201, "nome" to "Outro Nome"))
        assertEquals("Outro Nome", c.aluno().nome)
        assertEquals(1, c.db.alunoDao().todosIncl().size)
    }

    @Test
    fun exclusaoMaisNovaSePropagaSemApagarALinha() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(201, "deleted" to 1))
        assertEquals(true, c.aluno().deleted)
        assertTrue(c.repo.listarTodosAlunos().isEmpty())
    }

    // ---- temValor: campo ausente é falta de informação ----

    @Test
    fun professorAusenteNaoDesmarca() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(300))
        assertEquals(300L, c.aluno().updatedAt) // a linha foi aplicada, não ignorada
        assertEquals(true, c.aluno().professor)
    }

    @Test
    fun professorComCelulaVaziaNaoDesmarca() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(300, "professor" to ""))
        assertEquals(300L, c.aluno().updatedAt) // a linha foi aplicada, não ignorada
        assertEquals(true, c.aluno().professor)
    }

    @Test
    fun professorNuloNaoDesmarca() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(300, "professor" to null))
        assertEquals(300L, c.aluno().updatedAt) // a linha foi aplicada, não ignorada
        assertEquals(true, c.aluno().professor)
    }

    @Test
    fun professorZeroExplicitoDesmarca() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(300, "professor" to 0))
        assertEquals(false, c.aluno().professor)
    }

    @Test
    fun nascimentoAusenteOuVazioNaoApaga() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(300))
        assertEquals(nascimento, c.aluno().dataNascimento)
        c.aplicarAluno(alunoNuvem(301, "dataNascimento" to ""))
        assertEquals(301L, c.aluno().updatedAt) // a linha foi aplicada, não ignorada
        assertEquals(nascimento, c.aluno().dataNascimento)
    }

    @Test
    fun nascimentoAnteriorA1970EhAceitoPeloApp() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(300, "dataNascimento" to -600_000_000_000L))
        assertEquals(-600_000_000_000L, c.aluno().dataNascimento)
    }

    @Test
    fun dataEmTextoBrasileiroEhLida() = runBlocking {
        val c = celularComAluno()
        c.aplicarAluno(alunoNuvem(300, "dataNascimento" to "15/03/1960"))
        assertEquals(LocalDate.of(1960, 3, 15).toMillis(), c.aluno().dataNascimento)
    }

    @Test
    fun chamadaComDataIlegivelMantemADataLocal() = runBlocking {
        val c = Celular()
        fun chamada(updatedAt: Long, data: Any) = json("uid" to "ch1", "classeUid" to "c1",
            "data" to data, "licao" to 1, "oferta" to 10.5, "visitantes" to 0,
            "updatedAt" to updatedAt, "deleted" to 0)
        c.repo.aplicarSync(daNuvem("classes" to listOf(classeNuvem()), "chamadas" to listOf(chamada(100, 1_700_000_000_000L))))
        c.repo.aplicarSync(daNuvem("classes" to listOf(classeNuvem()), "chamadas" to listOf(chamada(200, "lixo"))))
        assertEquals(200L, c.db.chamadaDao().porUid("ch1")!!.updatedAt)
        assertEquals(1_700_000_000_000L, c.db.chamadaDao().porUid("ch1")!!.data)
    }

    @Test
    fun linhaSemUidOuSemPaiEhIgnorada() = runBlocking {
        val c = Celular()
        c.repo.aplicarSync(daNuvem(
            "classes" to listOf(classeNuvem(uid = "")),
            "alunos" to listOf(alunoNuvem(100))
        ))
        assertTrue(c.db.classeDao().todosIncl().isEmpty())
        assertTrue(c.db.alunoDao().todosIncl().isEmpty())
    }
}
