package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** O telefone digitado num celular precisa chegar ao outro pela sincronização (e pela planilha). */
class TelefoneSincronizaTest : BaseBancoTest() {

    @Test
    fun telefoneDigitadoNumCelularApareceNoOutro() = runBlocking {
        val a = Celular()
        val b = Celular()
        val classeId = a.repo.salvarClasse(Classe(nome = "Classe Teste"))
        val id = a.repo.salvarAluno(Aluno(classeId = classeId, nome = "Pessoa Teste"))
        b.repo.aplicarSync(a.repo.montarPayloadSync())
        assertEquals("", b.db.alunoDao().todosIncl().single().telefone)

        a.repo.salvarTelefone(id, "(11) 91234-5678")
        b.repo.aplicarSync(a.repo.montarPayloadSync())

        assertEquals("(11) 91234-5678", b.db.alunoDao().todosIncl().single().telefone)
    }
}
