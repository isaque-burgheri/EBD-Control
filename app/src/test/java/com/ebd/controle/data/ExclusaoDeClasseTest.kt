package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uma classe com membros não pode ser excluída: eles ficariam órfãos. */
class ExclusaoDeClasseTest : BaseBancoTest() {

    private suspend fun Celular.classe(nome: String) = repo.salvarClasse(Classe(nome = nome))
        .let { db.classeDao().todosIncl().first { c -> c.id == it } }

    @Test
    fun classeComMembroNaoEhExcluida() = runBlocking {
        val c = Celular()
        val classe = c.classe("Classe Teste")
        c.repo.salvarAluno(Aluno(classeId = classe.id, nome = "Pessoa Teste"))

        assertFalse(c.repo.deletarClasse(classe))
        assertEquals(false, c.db.classeDao().porUid(classe.uid!!)!!.deleted)
        assertEquals(1, c.repo.membrosDaClasse(classe.id))
    }

    @Test
    fun membroInativoTambemImpedeAExclusao() = runBlocking {
        val c = Celular()
        val classe = c.classe("Classe Teste")
        c.repo.salvarAluno(Aluno(classeId = classe.id, nome = "Pessoa Teste", ativo = false))
        assertFalse(c.repo.deletarClasse(classe))
    }

    @Test
    fun classeVaziaOuSoComMembrosExcluidosEhExcluida() = runBlocking {
        val c = Celular()
        val classe = c.classe("Classe Teste")
        val id = c.repo.salvarAluno(Aluno(classeId = classe.id, nome = "Pessoa Teste"))
        c.repo.deletarAluno(c.db.alunoDao().porId(id)!!)

        assertEquals(0, c.repo.membrosDaClasse(classe.id))
        assertTrue(c.repo.deletarClasse(classe))
        assertEquals(true, c.db.classeDao().porUid(classe.uid!!)!!.deleted)
    }
}
