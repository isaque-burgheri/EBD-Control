package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SalvarChamadaCompletaTest : BaseBancoTest() {

    private val domingo = LocalDate.of(2026, 11, 29).toMillis()

    private class Cenario(val c: Celular, val classe: Long, val a1: Long, val a2: Long) {
        val domingo: Long = LocalDate.of(2026, 11, 29).toMillis()
    }

    private fun cenario(): Cenario = runBlocking {
        val c = Celular()
        val classe = c.repo.salvarClasse(Classe(nome = "Classe Teste"))
        Cenario(c, classe,
            c.repo.salvarAluno(Aluno(classeId = classe, nome = "Pessoa 1")),
            c.repo.salvarAluno(Aluno(classeId = classe, nome = "Pessoa 2")))
    }

    private fun Cenario.salvar(
        presencas: List<Presenca>, visitantes: List<Visitante> = emptyList(),
        licao: Int = 0, oferta: Double = 0.0
    ) = runBlocking {
        c.repo.salvarChamadaCompleta(Chamada(classeId = classe, data = domingo, licao = licao, oferta = oferta), presencas, visitantes)
    }

    private fun Cenario.visita(nome: String, telefone: String = "") =
        Visitante(nome = nome, telefone = telefone, data = domingo, classeId = classe)

    private fun Cenario.presencas(p1: Boolean = false, p2: Boolean = false) = listOf(
        Presenca(chamadaId = 0, alunoId = a1, presente = p1),
        Presenca(chamadaId = 0, alunoId = a2, presente = p2))

    @Test
    fun gravaChamadaPresencasEVisitantesDeUmaVez() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(p1 = true), listOf(k.visita("Visita 1"), k.visita("Visita 2", "000")), licao = 4, oferta = 10.0)

        assertEquals(1, k.c.db.chamadaDao().todosIncl().size)
        assertEquals(2, k.c.db.presencaDao().todosIncl().size)
        assertEquals(1, k.c.db.presencaDao().todosIncl().count { it.presente })
        assertEquals(setOf("Visita 1", "Visita 2"), k.c.db.visitanteDao().todosIncl().map { it.nome }.toSet())
        assertEquals(2, k.c.db.chamadaDao().todosIncl().single().visitantes)
    }

    @Test
    fun salvarDeNovoNoMesmoDiaAtualizaEmVezDeDuplicar() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(p1 = false))
        k.salvar(k.presencas(p1 = true))

        assertEquals(1, k.c.db.chamadaDao().todosIncl().size)
        assertEquals(2, k.c.db.presencaDao().todosIncl().size)
        assertEquals(true, k.c.db.presencaDao().todosIncl().first { it.alunoId == k.a1 }.presente)
    }

    // ---- visitantes: salvar de novo (toque duplo, rotação no meio do salvar) não duplica ----

    @Test
    fun salvarOsMesmosVisitantesDuasVezesNaoDuplica() = runBlocking {
        val k = cenario()
        val visitas = listOf(k.visita("Visita 1"), k.visita("Visita 2"))
        k.salvar(k.presencas(), visitas)
        k.salvar(k.presencas(), visitas)

        assertEquals(2, k.c.db.visitanteDao().todosIncl().size)
        assertEquals(2, k.c.db.chamadaDao().todosIncl().single().visitantes)
    }

    @Test
    fun visitanteNovoSomaSemRepetirOsAnteriores() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(), listOf(k.visita("Visita 1")))
        k.salvar(k.presencas(), listOf(k.visita("Visita 2")))

        assertEquals(2, k.c.db.visitanteDao().todosIncl().size)
        assertEquals(2, k.c.db.chamadaDao().todosIncl().single().visitantes)
    }

    @Test
    fun visitanteIgualEmOutroCelularConvergeEmUmaLinha() = runBlocking {
        val a = cenario()
        a.salvar(a.presencas(), listOf(a.visita("Visita 1")))

        // O outro celular já recebeu a classe e a chamada pela sincronização...
        val b = Celular()
        b.repo.aplicarSync(a.c.repo.montarPayloadSync())
        val classeB = b.db.classeDao().todosIncl().single()
        val alunoB = b.db.alunoDao().todosIncl().first()
        // ...e, offline, lança a mesma visita, digitada de outro jeito.
        b.repo.salvarChamadaCompleta(
            Chamada(classeId = classeB.id, data = a.domingo, licao = 0),
            listOf(Presenca(chamadaId = 0, alunoId = alunoB.id)),
            listOf(Visitante(nome = "visita 1 ", data = a.domingo, classeId = classeB.id))
        )
        a.c.repo.aplicarSync(b.repo.montarPayloadSync())

        assertEquals(1, a.c.db.visitanteDao().todosIncl().size)
        assertEquals(1, b.db.visitanteDao().todosIncl().size)
    }

    @Test
    fun visitanteExcluidoVoltaSeForLancadoDeNovo() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(), listOf(k.visita("Visita 1")))
        k.c.repo.deletarVisitante(k.c.db.visitanteDao().todosIncl().single())
        k.salvar(k.presencas(), listOf(k.visita("Visita 1")))

        assertEquals(1, k.c.db.visitanteDao().todosIncl().size)
        assertEquals(false, k.c.db.visitanteDao().todosIncl().single().deleted)
    }

    @Test
    fun doisHomonimosNoMesmoSalvamentoSaoDuasPessoasEContinuamAssimAoSalvarDeNovo() = runBlocking {
        val k = cenario()
        val visitas = listOf(k.visita("Maria"), k.visita("Maria", "111"))
        k.salvar(k.presencas(), visitas)
        k.salvar(k.presencas(), visitas)

        assertEquals(2, k.c.db.visitanteDao().todosIncl().size)
        assertEquals(2, k.c.db.chamadaDao().todosIncl().single().visitantes)
    }

    @Test
    fun visitanteComHoraDiferenteNoMesmoDiaEntraNaContagem() = runBlocking {
        val k = cenario()
        k.c.repo.salvarVisitante(Visitante(nome = "Da tela de visitantes", data = k.domingo + 3_600_000L, classeId = k.classe))
        k.salvar(k.presencas(), listOf(k.visita("Da chamada")))

        assertEquals(2, k.c.db.chamadaDao().todosIncl().single().visitantes)
    }

    @Test
    fun chamadaAntigaComContadorESemLinhasNaoEhZerada() = runBlocking {
        val k = cenario()
        k.c.repo.salvarChamadaCompleta(Chamada(classeId = k.classe, data = k.domingo, visitantes = 3), k.presencas(), emptyList())
        k.c.repo.salvarChamadaCompleta(Chamada(classeId = k.classe, data = k.domingo, visitantes = 3, licao = 9), k.presencas(), emptyList())

        assertEquals(3, k.c.db.chamadaDao().todosIncl().single().visitantes)
    }

    @Test
    fun telefoneQueFaltavaEhCompletadoAoLancarDeNovo() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(), listOf(k.visita("Visita 1")))
        k.salvar(k.presencas(), listOf(k.visita("Visita 1", "999")))

        assertEquals("999", k.c.db.visitanteDao().todosIncl().single().telefone)
    }

    // ---- "grave só as diferenças" (CLAUDE.md) ----

    private fun pausa() = Thread.sleep(5) // garante um carimbo de tempo diferente

    @Test
    fun salvarSemMudarNadaNaoMexeNoCarimboDeNinguem() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(p1 = true), licao = 3, oferta = 5.0)
        val chamadaAntes = k.c.db.chamadaDao().todosIncl().single().updatedAt
        val presencasAntes = k.c.db.presencaDao().todosIncl().associate { it.alunoId to it.updatedAt }
        pausa()
        k.salvar(k.presencas(p1 = true), licao = 3, oferta = 5.0)

        assertEquals(chamadaAntes, k.c.db.chamadaDao().todosIncl().single().updatedAt)
        assertEquals(presencasAntes, k.c.db.presencaDao().todosIncl().associate { it.alunoId to it.updatedAt })
    }

    @Test
    fun mudarUmaPresencaMexeSoNela() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(p1 = false, p2 = false))
        val antes = k.c.db.presencaDao().todosIncl().associate { it.alunoId to it.updatedAt }
        pausa()
        k.salvar(k.presencas(p1 = true, p2 = false))
        val depois = k.c.db.presencaDao().todosIncl().associate { it.alunoId to it.updatedAt }

        assert(depois.getValue(k.a1)!! > antes.getValue(k.a1)!!) { "a presença mudada deveria ter carimbo novo" }
        assertEquals(antes.getValue(k.a2), depois.getValue(k.a2))
    }

    @Test
    fun mudarALicaoAtualizaAChamadaEMantemAsPresencas() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(p1 = true), licao = 3)
        val presencasAntes = k.c.db.presencaDao().todosIncl().associate { it.alunoId to it.updatedAt }
        val chamadaAntes = k.c.db.chamadaDao().todosIncl().single().updatedAt!!
        pausa()
        k.salvar(k.presencas(p1 = true), licao = 4)

        val chamada = k.c.db.chamadaDao().todosIncl().single()
        assertEquals(4, chamada.licao)
        assert(chamada.updatedAt!! > chamadaAntes)
        assertEquals(presencasAntes, k.c.db.presencaDao().todosIncl().associate { it.alunoId to it.updatedAt })
    }

    @Test
    fun salvarDeNovoDepoisDeExcluirDeixaUmaChamadaAtivaComTodasAsPresencas() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(p1 = true))
        k.c.repo.deletarChamada(k.c.db.chamadaDao().todosIncl().single())
        k.salvar(k.presencas(p1 = true))

        val ativas = k.c.db.chamadaDao().todosIncl().filter { it.deleted != true }
        assertEquals(1, ativas.size)
        val doDia = k.c.db.presencaDao().todosIncl().filter { it.chamadaId == ativas.single().id }
        assertEquals(2, doDia.size)
        assertEquals(true, doDia.all { it.deleted != true })
    }

    // ---- dois celulares: a tela guarda uma foto de quando abriu ----

    private fun Cenario.salvarComo(
        alterados: Set<Long>?, licaoEditada: Boolean, ofertaEditada: Boolean = licaoEditada,
        presencas: List<Presenca>, licao: Int = 0, oferta: Double = 0.0
    ) = runBlocking {
        c.repo.salvarChamadaCompleta(
            Chamada(classeId = classe, data = domingo, licao = licao, oferta = oferta),
            presencas, emptyList(), alunosAlterados = alterados,
            licaoEditada = licaoEditada, ofertaEditada = ofertaEditada)
    }

    private fun Cenario.presente(aluno: Long) = runBlocking {
        c.db.presencaDao().todosIncl().first { it.alunoId == aluno }.presente
    }

    @Test
    fun presencaQueOutroCelularMudouNaoEhSobrescritaPelaFotoAntigaDaTela() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(p1 = false, p2 = false))
        // Outro celular marca a Pessoa 2 como presente (chegou pela sincronização)...
        k.salvar(k.presencas(p1 = false, p2 = true))
        // ...e esta tela, aberta antes disso, só tocou na Pessoa 1, mas ainda "vê" a 2 ausente.
        k.salvarComo(alterados = setOf(k.a1), licaoEditada = false, presencas = k.presencas(p1 = true, p2 = false))

        assertEquals(true, k.presente(k.a1))
        assertEquals("a marcação do outro celular foi apagada", true, k.presente(k.a2))
    }

    @Test
    fun licaoEOfertaQueOutroCelularMudouSobrevivemSeAPessoaNaoMexeu() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(), licao = 3, oferta = 5.0)
        k.salvar(k.presencas(), licao = 4, oferta = 20.0)            // outro celular
        k.salvarComo(alterados = setOf(k.a1), licaoEditada = false,
            presencas = k.presencas(p1 = true), licao = 3, oferta = 5.0) // foto antiga da tela

        val chamada = k.c.db.chamadaDao().todosIncl().single()
        assertEquals(4, chamada.licao)
        assertEquals(20.0, chamada.oferta, 0.001)
    }

    @Test
    fun licaoEOfertaQueAPessoaEditouValem() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(), licao = 3, oferta = 5.0)
        k.salvarComo(alterados = emptySet(), licaoEditada = true, presencas = k.presencas(), licao = 9, oferta = 1.5)

        val chamada = k.c.db.chamadaDao().todosIncl().single()
        assertEquals(9, chamada.licao)
        assertEquals(1.5, chamada.oferta, 0.001)
    }

    @Test
    fun alunoQueAindaNaoTemPresencaEhCriadoMesmoSemTerSidoTocado() = runBlocking {
        val k = cenario()
        k.salvar(listOf(Presenca(chamadaId = 0, alunoId = k.a1, presente = true)))   // só a Pessoa 1 tem linha
        k.salvarComo(alterados = emptySet(), licaoEditada = false, presencas = k.presencas())

        assertEquals(2, k.c.db.presencaDao().todosIncl().size)
        assertEquals(true, k.presente(k.a1))     // a que já existia não foi mexida
    }

    @Test
    fun aMarcacaoTocadaPelaPessoaVence() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(p1 = true))
        k.salvarComo(alterados = setOf(k.a1), licaoEditada = false, presencas = k.presencas(p1 = false))
        assertEquals(false, k.presente(k.a1))
    }

    @Test
    fun editarSoALicaoNaoApagaAOfertaQueOutroCelularLancou() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(), licao = 3, oferta = 0.0)
        k.salvar(k.presencas(), licao = 3, oferta = 25.0)             // outro celular lançou a oferta
        // Esta tela, com a foto antiga (oferta em branco), só editou a lição.
        k.salvarComo(alterados = emptySet(), licaoEditada = true, ofertaEditada = false,
            presencas = k.presencas(), licao = 8, oferta = 0.0)

        val chamada = k.c.db.chamadaDao().todosIncl().single()
        assertEquals(8, chamada.licao)
        assertEquals(25.0, chamada.oferta, 0.001)
    }

    @Test
    fun editarSoAOfertaNaoApagaALicaoQueOutroCelularMudou() = runBlocking {
        val k = cenario()
        k.salvar(k.presencas(), licao = 3, oferta = 5.0)
        k.salvar(k.presencas(), licao = 6, oferta = 5.0)              // outro celular mudou a lição
        k.salvarComo(alterados = emptySet(), licaoEditada = false, ofertaEditada = true,
            presencas = k.presencas(), licao = 3, oferta = 12.0)

        val chamada = k.c.db.chamadaDao().todosIncl().single()
        assertEquals(6, chamada.licao)
        assertEquals(12.0, chamada.oferta, 0.001)
    }
}
