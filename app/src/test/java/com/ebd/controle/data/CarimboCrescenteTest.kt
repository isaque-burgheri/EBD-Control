package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Última alteração vence" compara estritamente `updatedAt`. Se duas edições da mesma linha
 * recebessem o mesmo carimbo (relógio com pouca precisão) ou um carimbo MENOR (relógio do
 * celular acertado para trás), a segunda edição seria ignorada pela planilha e perdida.
 */
class CarimboCrescenteTest : BaseBancoTest() {

    private suspend fun Celular.carimboDoAluno(): Long = db.alunoDao().todosIncl().single().updatedAt!!

    @Test
    fun duasEdicoesSeguidasTemCarimbosDiferentes() = runBlocking {
        val c = Celular()
        val classeId = c.repo.salvarClasse(Classe(nome = "Classe Teste"))
        val id = c.repo.salvarAluno(Aluno(classeId = classeId, nome = "Pessoa Teste"))
        var anterior = c.carimboDoAluno()
        repeat(50) {
            c.repo.salvarAluno(c.db.alunoDao().porId(id)!!.copy(telefone = "$it"))
            val atual = c.carimboDoAluno()
            assertTrue("carimbo $atual não passou de $anterior", atual > anterior)
            anterior = atual
        }
    }

    @Test
    fun relogioAcertadoParaTrasNaoGeraCarimboMenorQueODoBanco() = runBlocking {
        val c = Celular()
        val classeId = c.repo.salvarClasse(Classe(nome = "Classe Teste"))
        // Linha que veio da nuvem com carimbo no futuro (outro celular com relógio adiantado).
        val futuro = System.currentTimeMillis() + 10 * 24 * 3600_000L
        c.repo.aplicarSync(daNuvem(
            "classes" to listOf(classeNuvem("c1", updatedAt = 100)),
            "alunos" to listOf(alunoNuvem(futuro))))

        // App reaberto: um Repository novo sobre o mesmo banco, relógio atual (menor que `futuro`).
        val reaberto = Repository(c.db)
        reaberto.semearCarimbo()
        val id = c.db.alunoDao().porUid("a1")!!.id
        reaberto.salvarAluno(c.db.alunoDao().porId(id)!!.copy(telefone = "999"))

        assertTrue(c.carimboDoAluno() > futuro)
        assertTrue(classeId > 0)
    }
}
