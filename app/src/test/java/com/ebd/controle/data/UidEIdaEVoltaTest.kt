package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

private val DOMINGO = LocalDate.of(2026, 11, 29).toMillis()

/** Preenche as 9 tabelas com dados fictícios e valores diferentes do padrão. */
private suspend fun popular(db: AppDatabase, repo: Repository) {
    val classe = repo.salvarClasse(Classe(nome = "Classe Teste", faixaEtaria = "Adultos", professores = "Prof. Fictício"))
    val aluno = repo.salvarAluno(Aluno(classeId = classe, nome = "Pessoa Teste", dataNascimento = 500_000_000_000L,
        telefone = "000", cargo = "Membro", ativo = true, especial = true, professor = true))
    repo.salvarChamada(Chamada(classeId = classe, data = DOMINGO, licao = 7, oferta = 12.5, visitantes = 1),
        listOf(Presenca(chamadaId = 0, alunoId = aluno, presente = true, biblia = true, revista = true)))
    repo.salvarVisitante(Visitante(nome = "Visitante Teste", telefone = "111", data = DOMINGO,
        classeId = classe, observacao = "obs", convertido = true))
    repo.marcarRevista(aluno, 2026, 4, temRevista = true, pago = true)
    repo.salvarCriterio(CriterioPontuacao(nome = "Critério Teste", pontos = 5, grupo = "CESTA",
        porQuantidade = true, ordem = 3, ativo = true))
    val criterio = db.criterioPontuacaoDao().todosIncl().first()
    repo.marcarPonto(aluno, criterio, DOMINGO, 3)
    repo.salvarContribuicao(aluno, 2026, 11, 20.0, FORMA_PIX, DOMINGO, "obs")
}

/**
 * Segunda leva, ligada a outra classe e outro aluno: com uma linha só por tabela, todos
 * os ids valem 1 e um vínculo trocado passaria despercebido. Inclui um aluno inativo
 * (o padrão do backup é ativo) e uma exclusão lógica.
 */
private suspend fun popularSegundo(db: AppDatabase, repo: Repository) {
    val classe = repo.salvarClasse(Classe(nome = "Segunda Classe"))
    val aluno = repo.salvarAluno(Aluno(classeId = classe, nome = "Outra Pessoa", ativo = false))
    val outroDia = DOMINGO - 7 * 86_400_000L
    repo.salvarChamada(Chamada(classeId = classe, data = outroDia),
        listOf(Presenca(chamadaId = 0, alunoId = aluno, presente = false)))
    repo.salvarVisitante(Visitante(nome = "Visitante Excluído", data = outroDia, classeId = classe))
    repo.deletarVisitante(db.visitanteDao().todosIncl().last())
    repo.salvarCriterio(CriterioPontuacao(nome = "Outro Critério", pontos = 1, ativo = false))
    repo.marcarRevista(aluno, 2026, 3, temRevista = true, pago = false)
    repo.marcarPonto(aluno, db.criterioPontuacaoDao().todosIncl().last(), outroDia, 1)
    repo.salvarContribuicao(aluno, 2026, 10, 7.0, FORMA_DINHEIRO, outroDia, "")
}

/** Linhas de cada tabela, para comparar dois bancos campo a campo. */
private suspend fun foto(repo: Repository): DadosBackup = repo.coletarParaBackup()

class UidDeterministicoTest : BaseBancoTest() {

    @Test
    fun salvarDuasVezesNaoDuplicaNenhumFatoUnico() = runBlocking {
        val c = Celular()
        popular(c.db, c.repo)
        val aluno = c.db.alunoDao().todosIncl().single()
        val classe = c.db.classeDao().todosIncl().single()
        val criterio = c.db.criterioPontuacaoDao().todosIncl().single()

        c.repo.salvarChamada(Chamada(classeId = classe.id, data = DOMINGO),
            listOf(Presenca(chamadaId = 0, alunoId = aluno.id)))
        c.repo.marcarRevista(aluno.id, 2026, 4, temRevista = false, pago = false)
        c.repo.marcarPonto(aluno.id, criterio, DOMINGO, 1)
        c.repo.salvarContribuicao(aluno.id, 2026, 11, 30.0, FORMA_DINHEIRO, DOMINGO, "")

        val chamada = c.db.chamadaDao().todosIncl().single()
        assertEquals("${chamada.uid}:${aluno.uid}", c.db.presencaDao().todosIncl().single().uid)
        assertEquals("${aluno.uid}:2026:4", c.db.revistaAlunoDao().todosIncl().single().uid)
        assertEquals("${aluno.uid}:${criterio.uid}:$DOMINGO", c.db.pontoLancamentoDao().todosIncl().single().uid)
        assertEquals("contrib:${aluno.uid}:2026:11", c.db.contribuicaoDao().todasIncl().single().uid)
    }

    @Test
    fun doisCelularesOfflineNoMesmoFatoConvergemEmUmaLinha() = runBlocking {
        val a = Celular()
        popular(a.db, a.repo)
        val b = Celular()
        b.repo.aplicarSync(a.repo.montarPayloadSync())

        for (c in listOf(a, b)) {
            val aluno = c.db.alunoDao().todosIncl().single()
            c.repo.salvarContribuicao(aluno.id, 2026, 12, 15.0, FORMA_PIX, DOMINGO, "")
        }
        a.repo.aplicarSync(b.repo.montarPayloadSync())

        assertEquals(1, a.db.contribuicaoDao().todasIncl().count { it.mes == 12 })
    }
}

class IdaEVoltaTest : BaseBancoTest() {

    @Test
    fun sincronizacaoLevaTodosOsCamposDas9Tabelas() = runBlocking {
        val a = Celular()
        popular(a.db, a.repo)
        popularSegundo(a.db, a.repo)
        val b = Celular()
        // Passa por texto, como na rede.
        b.repo.aplicarSync(JSONObject(a.repo.montarPayloadSync().toString()))
        // Em banco vazio os ids locais saem iguais, então a comparação é direta.
        assertEquals(foto(a.repo), foto(b.repo))
    }

    @Test
    fun backupRestauraTodosOsCamposDas9Tabelas() = runBlocking {
        val a = Celular()
        popular(a.db, a.repo)
        popularSegundo(a.db, a.repo)
        val b = Celular()
        importarBackup(b.repo, exportarBackup(a.repo))
        assertEquals(foto(a.repo), foto(b.repo))
    }
}

class BackupInvalidoTest : BaseBancoTest() {

    private fun recusaSemTocarNoBanco(arquivo: String) = runBlocking {
        val c = Celular()
        popular(c.db, c.repo)
        val antes = foto(c.repo)
        assertThrows(Exception::class.java) { runBlocking { importarBackup(c.repo, arquivo) } }
        assertEquals(antes, foto(c.repo))
    }

    @Test fun arquivoVazio() { recusaSemTocarNoBanco("{}") }
    @Test fun arquivoQueNaoEhJson() { recusaSemTocarNoBanco("isto não é json") }
    @Test fun versaoDoFuturo() { recusaSemTocarNoBanco("""{"versao":99,"classes":[{"id":1,"nome":"x"}]}""") }
    @Test fun semClasses() { recusaSemTocarNoBanco("""{"versao":4,"classes":[]}""") }
    @Test fun despejoDaSincronizacao() { recusaSemTocarNoBanco("""{"versao":4,"classes":[{"uid":"c1","nome":"x"}]}""") }

    @Test fun linhaSemCampoObrigatorio() {
        recusaSemTocarNoBanco("""{"versao":4,"classes":[{"id":1,"nome":"x"}],"alunos":[{"id":1}]}""")
    }

    /**
     * O arquivo é lido sem erro e só falha na GRAVAÇÃO (id repetido), depois de o banco já
     * ter sido esvaziado. É este caso que prova que a transação desfaz tudo.
     */
    @Test
    fun falhaAoGravarDesfazARestauracaoInteira() {
        val aluno = """{"id":1,"classeId":1,"nome":"x"}"""
        recusaSemTocarNoBanco("""{"versao":4,"classes":[{"id":1,"nome":"x"}],"alunos":[$aluno,$aluno]}""")
    }

    @Test fun backupParcial() { recusaSemTocarNoBanco("""{"versao":4,"classes":[{"id":1,"nome":"x"}]}""") }

    private val todasVazias = """"alunos":[],"chamadas":[],"presencas":[],"visitantes":[],"revistasAlunos":[],""" +
        """"criterios":[],"pontos":[],"contribuicoes":[]"""

    @Test fun faltaUmaTabelaNaVersaoAtual() {
        recusaSemTocarNoBanco("""{"versao":4,"classes":[{"id":1,"nome":"x"}],"alunos":[],"chamadas":[],"presencas":[]}""")
    }
    @Test fun tabelaQueNaoEhLista() {
        recusaSemTocarNoBanco("""{"versao":4,"classes":[{"id":1,"nome":"x"}],"alunos":"x","chamadas":[],"presencas":[],"visitantes":[],"revistasAlunos":[],"criterios":[],"pontos":[],"contribuicoes":[]}""")
    }
    @Test fun itemQueNaoEhObjeto() {
        recusaSemTocarNoBanco("""{"versao":4,"classes":[{"id":1,"nome":"x"}],"alunos":[7],"chamadas":[],"presencas":[],"visitantes":[],"revistasAlunos":[],"criterios":[],"pontos":[],"contribuicoes":[]}""")
    }
    @Test fun versaoAntigaSemPresencas() {
        recusaSemTocarNoBanco("""{"versao":3,"classes":[{"id":1,"nome":"x"}],"alunos":[],"chamadas":[]}""")
    }

    @Test
    fun versaoAntigaComAsTabelasDaEpocaAindaRestaura() = runBlocking {
        val c = Celular()
        val total = importarBackup(c.repo, """{"versao":3,"classes":[{"id":1,"nome":"x"}],"alunos":[],"chamadas":[],"presencas":[]}""")
        assertEquals(1, total)
        assertEquals("x", c.db.classeDao().todosIncl().single().nome)
    }

    @Test
    fun arquivoCompletoComTabelasVaziasRestaura() = runBlocking {
        val c = Celular()
        assertEquals(1, importarBackup(c.repo, """{"versao":4,"classes":[{"id":1,"nome":"x"}],$todasVazias}"""))
    }
}
