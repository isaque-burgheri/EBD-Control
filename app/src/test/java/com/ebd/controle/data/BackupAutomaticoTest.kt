package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class BackupAutomaticoTest : BaseBancoTest() {

    @Before @After
    fun limparPasta() { File(contexto.filesDir, "backups").deleteRecursively() }

    private fun celularComDados() = Celular().also {
        runBlocking {
            val classe = it.repo.salvarClasse(Classe(nome = "Classe Teste"))
            it.repo.salvarAluno(Aluno(classeId = classe, nome = "Pessoa Teste"))
        }
    }

    private fun automatico(c: Celular) = BackupAutomatico(contexto, c.repo)

    @Test
    fun copiaGravadaAbreDeVoltaEPreservaOsDados() = runBlocking {
        val c = celularComDados()
        val arquivo = automatico(c).criar(BackupAutomatico.Tipo.DIARIO)
        assertNotNull(arquivo)
        assertEquals(c.repo.coletarParaBackup(), lerBackup(arquivo!!.readText()))
    }

    @Test
    fun bancoVazioNaoGeraCopia() = runBlocking {
        val c = Celular()
        assertNull(automatico(c).criar(BackupAutomatico.Tipo.SEGURANCA, "reset"))
        assertTrue(automatico(c).listar().isEmpty())
    }

    @Test
    fun guardaSoAsUltimas14DiariasE15DeSegurancaSemUmaExpulsarAOutra() = runBlocking {
        val c = celularComDados()
        val auto = automatico(c)
        repeat(16) { i ->
            val f = auto.criar(BackupAutomatico.Tipo.DIARIO, "n$i")!!
            f.setLastModified(1_000_000L + i * 1000) // ordem determinística
        }
        repeat(17) { i ->
            val f = auto.criar(BackupAutomatico.Tipo.SEGURANCA, "s$i")!!
            f.setLastModified(5_000_000L + i * 1000)
        }
        val copias = auto.listar()
        assertEquals(14, copias.count { it.tipo == BackupAutomatico.Tipo.DIARIO })
        assertEquals(15, copias.count { it.tipo == BackupAutomatico.Tipo.SEGURANCA })
        assertTrue("a mais nova diária foi apagada", copias.any { it.arquivo.name.endsWith("-n15.json") })
        assertTrue("a mais velha diária deveria ter saído", copias.none { it.arquivo.name.endsWith("-n0.json") })
        assertTrue("a mais nova de segurança foi apagada", copias.any { it.arquivo.name.endsWith("-s16.json") })
    }

    @Test
    fun diariaSoUmaVezPorDia() = runBlocking {
        val c = celularComDados()
        val auto = automatico(c)
        assertNotNull(auto.diarioSeNecessario())
        assertNull(auto.diarioSeNecessario())
        // Passado um dia, faz de novo.
        auto.listar().single().arquivo.setLastModified(System.currentTimeMillis() - 25L * 3600 * 1000)
        assertNotNull(auto.diarioSeNecessario())
    }

    @Test
    fun naoConseguirGravarLancaExcecaoParaQuemVaiApagarAbortar() {
        val c = celularComDados()
        // A "pasta" de cópias é um arquivo comum: impossível gravar dentro dela.
        File(contexto.filesDir, "backups").apply { deleteRecursively(); writeText("não sou pasta") }
        assertThrows(Exception::class.java) {
            runBlocking { automatico(c).criar(BackupAutomatico.Tipo.SEGURANCA, "reset") }
        }
    }

    @Test
    fun diariaQueFalhaNaoDerrubaOApp() = runBlocking {
        val c = celularComDados()
        File(contexto.filesDir, "backups").apply { deleteRecursively(); writeText("não sou pasta") }
        assertNull(automatico(c).diarioSeNecessario())
        assertTrue(automatico(c).ultimoErro.isNotBlank())
    }

    @Test
    fun resetNaoApagaNadaSeAFalhaOcorreAntes() = runBlocking {
        // Mesma sequência da tela: cópia primeiro, limpeza depois, sob o mesmo bloco.
        val c = celularComDados()
        File(contexto.filesDir, "backups").apply { deleteRecursively(); writeText("não sou pasta") }
        val resultado = runCatching {
            automatico(c).criar(BackupAutomatico.Tipo.SEGURANCA, "reset")
            c.repo.limparTudo()
        }
        assertTrue(resultado.isFailure)
        assertEquals(1, c.db.classeDao().todosIncl().size)
        assertEquals(1, c.db.alunoDao().todosIncl().size)
    }

    /** Celular recém-instalado: só os critérios de fábrica, nenhuma classe. */
    private fun celularNovo() = Celular().also {
        runBlocking { it.repo.salvarCriterio(CriterioPontuacao(nome = "Critério de fábrica", pontos = 5)) }
    }

    @Test
    fun aparelhoNovoSoComCriteriosAindaGeraACopiaDeSeguranca() = runBlocking {
        val c = celularNovo()
        assertNotNull(automatico(c).criar(BackupAutomatico.Tipo.SEGURANCA, "restauracao"))
    }

    @Test
    fun restaurarUmBackupEmAparelhoNovoFuncionaComACopiaDeSegurancaNoCaminho() = runBlocking {
        val origem = celularComDados()
        val arquivo = exportarBackup(origem.repo)

        val novo = celularNovo()
        // A mesma sequência da tela: cópia de segurança primeiro, restauração depois.
        automatico(novo).criar(BackupAutomatico.Tipo.SEGURANCA, "restauracao")
        importarBackup(novo.repo, arquivo)

        assertEquals("Classe Teste", novo.db.classeDao().todosIncl().single().nome)
    }

    @Test
    fun aCopiaAutomaticaEhCompactaEMenorQueOBackupExportado() = runBlocking {
        val c = celularComDados()
        val copia = automatico(c).criar(BackupAutomatico.Tipo.DIARIO)!!
        assertTrue(copia.length() < exportarBackup(c.repo).length)
    }
}
