package com.ebd.controle.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MesclarRascunhoTest {

    private fun m(vararg p: Triple<Long, Long, Int>): Map<Long, Map<Long, Int>> =
        p.groupBy({ it.first }, { it.second to it.third }).mapValues { it.value.toMap() }

    private val presencaDoAluno1 = Triple(1L, 10L, 1)
    private val pontualidadeDoAluno1 = Triple(1L, 11L, 1)
    private val presencaDoAluno2 = Triple(2L, 10L, 1)

    @Test
    fun pontoQueChegouDeOutroCelularApareceSemVirarPendencia() {
        val base = m()
        val rascunho = m()                                   // a pessoa não mexeu em nada
        val novoSalvo = m(presencaDoAluno2)                  // outro celular marcou o aluno 2
        assertEquals(novoSalvo, mesclarRascunho(base, rascunho, novoSalvo))
    }

    @Test
    fun oQueAPessoaMarcouFicaMesmoQueOBancoTenhaMudadoNoutroLugar() {
        val base = m()
        val rascunho = m(presencaDoAluno1)                   // a pessoa marcou o aluno 1
        val novoSalvo = m(presencaDoAluno2)                  // outro celular marcou o aluno 2
        assertEquals(m(presencaDoAluno1, presencaDoAluno2), mesclarRascunho(base, rascunho, novoSalvo))
    }

    @Test
    fun desmarcarDeProposito_valeMesmoSeOBancoAindaTemOPonto() {
        val base = m(presencaDoAluno1)
        val rascunho = m()                                   // a pessoa DESMARCOU
        val novoSalvo = m(presencaDoAluno1)
        assertEquals(m(), mesclarRascunho(base, rascunho, novoSalvo))
    }

    @Test
    fun pontoRemovidoNoutroCelularSomeSeAPessoaNaoTocou() {
        val base = m(presencaDoAluno1, pontualidadeDoAluno1)
        val rascunho = base
        val novoSalvo = m(presencaDoAluno1)                  // outro celular removeu a pontualidade
        assertEquals(m(presencaDoAluno1), mesclarRascunho(base, rascunho, novoSalvo))
    }

    @Test
    fun quantidadeAlteradaPelaPessoaVenceAlteradaPorOutro() {
        val base = m(Triple(1L, 20L, 2))
        val rascunho = m(Triple(1L, 20L, 5))
        val novoSalvo = m(Triple(1L, 20L, 3))
        assertEquals(m(Triple(1L, 20L, 5)), mesclarRascunho(base, rascunho, novoSalvo))
    }

    @Test
    fun semBaseTudoQueEstaNoRascunhoContaComoDaPessoa() {
        // Rascunho antigo, guardado antes de existir a base: o que está nele é preservado.
        val rascunho = m(presencaDoAluno1)
        val novoSalvo = m(presencaDoAluno2)
        assertEquals(m(presencaDoAluno1, presencaDoAluno2), mesclarRascunho(emptyMap(), rascunho, novoSalvo))
    }

    @Test
    fun tudoIgualNaoMudaNada() {
        val x = m(presencaDoAluno1, presencaDoAluno2)
        assertEquals(x, mesclarRascunho(x, x, x))
    }
}
