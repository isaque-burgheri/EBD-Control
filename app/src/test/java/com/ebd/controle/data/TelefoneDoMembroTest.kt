package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Telefone digitado na tela Faltantes: grava só ele, avança o carimbo e não mexe no resto. */
class TelefoneDoMembroTest : BaseBancoTest() {

    @Test
    fun salvaSoOTelefoneEPreservaOResto() = runBlocking {
        val c = Celular()
        val classeId = c.repo.salvarClasse(Classe(nome = "Classe Teste"))
        val id = c.repo.salvarAluno(Aluno(classeId = classeId, nome = "Pessoa Teste", cargo = "Diácono"))
        val antes = c.db.alunoDao().porId(id)!!

        c.repo.salvarTelefone(id, "(11) 91234-5678")

        val depois = c.db.alunoDao().porId(id)!!
        assertEquals("(11) 91234-5678", depois.telefone)
        assertEquals("Pessoa Teste", depois.nome)
        assertEquals("Diácono", depois.cargo)
        assertEquals(antes.uid, depois.uid)
        assertTrue(depois.updatedAt!! > antes.updatedAt!!)
    }

    @Test
    fun mesmoTelefoneNaoMexeNoCarimbo() = runBlocking {
        val c = Celular()
        val classeId = c.repo.salvarClasse(Classe(nome = "Classe Teste"))
        val id = c.repo.salvarAluno(Aluno(classeId = classeId, nome = "Pessoa Teste", telefone = "11912345678"))
        val antes = c.db.alunoDao().porId(id)!!.updatedAt

        c.repo.salvarTelefone(id, "11912345678")

        assertEquals(antes, c.db.alunoDao().porId(id)!!.updatedAt)
    }

    @Test
    fun alunoInexistenteNaoFazNada() = runBlocking {
        val c = Celular()
        c.repo.salvarTelefone(999, "11912345678")
        assertTrue(c.db.alunoDao().todosIncl().isEmpty())
    }
}
