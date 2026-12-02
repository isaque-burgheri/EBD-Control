package com.ebd.controle.ui.screens

import com.ebd.controle.data.Aluno
import com.ebd.controle.data.Classe
import com.ebd.controle.data.Presenca
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChamadaRascunhoTest {

    private val c1 = Classe(id = 1, nome = "A")
    private val c2 = Classe(id = 2, nome = "B")
    private fun aluno(id: Long) = Aluno(id = id, classeId = 1, nome = "Pessoa $id")
    private val presente = Marca(presente = true, biblia = false, revista = false)
    private val tudo = Marca(presente = true, biblia = true, revista = true)

    // ---- classe escolhida ----

    @Test fun listaDeClassesAindaVaziaMantemAClasseDoRascunho() {
        assertEquals(5L, classeEscolhida(5L, emptyList()))
    }

    @Test fun semClasseAindaEListaVaziaContinuaSemClasse() {
        assertNull(classeEscolhida(null, emptyList()))
    }

    @Test fun classeQueAindaExisteEhMantida() {
        assertEquals(2L, classeEscolhida(2L, listOf(c1, c2)))
    }

    @Test fun classeExcluidaPorOutroCelularCaiParaAPrimeira() {
        assertEquals(1L, classeEscolhida(9L, listOf(c1, c2)))
    }

    @Test fun semClasseEscolheAPrimeira() {
        assertEquals(1L, classeEscolhida(null, listOf(c1, c2)))
    }

    // ---- reconciliação ----

    @Test
    fun alunosAindaCarregandoNaoApagamOsRascunho() {
        val atuais = mapOf(1L to presente, 2L to tudo)
        assertEquals(atuais, reconciliarMarcas(atuais, tocados = listOf(1L, 2L), alunos = emptyList(), presencas = emptyList()))
    }

    @Test
    fun marcacaoTocadaVenceOBancoENaoTocadaVemDoBanco() {
        val atuais = mapOf(1L to presente, 2L to Marca.VAZIA)
        val banco = listOf(
            Presenca(chamadaId = 1, alunoId = 1, presente = false),
            Presenca(chamadaId = 1, alunoId = 2, presente = true, biblia = true)
        )
        val r = reconciliarMarcas(atuais, tocados = listOf(1L), alunos = listOf(aluno(1), aluno(2)), presencas = banco)
        assertEquals(presente, r[1L])                                   // tocada: fica a da pessoa
        assertEquals(Marca(true, true, false), r[2L])                   // não tocada: do banco
    }

    @Test
    fun alunoSemPresencaGravadaComecaDesmarcado() {
        val r = reconciliarMarcas(emptyMap(), emptyList(), listOf(aluno(1)), emptyList())
        assertEquals(Marca.VAZIA, r[1L])
    }

    @Test
    fun alunoQueSaiuDaClasseSome() {
        val r = reconciliarMarcas(mapOf(1L to presente, 2L to presente), listOf(1L, 2L), listOf(aluno(1)), emptyList())
        assertEquals(setOf(1L), r.keys)
    }

    @Test
    fun tocadoQueAindaNaoTemMarcaComecaDesmarcado() {
        val r = reconciliarMarcas(emptyMap(), listOf(1L), listOf(aluno(1)), emptyList())
        assertEquals(Marca.VAZIA, r[1L])
    }

    // ---- há rascunho? ----

    @Test fun nadaFeitoNaoEhRascunho() {
        assertFalse(temRascunho(emptyList(), false, 0, "", ""))
    }

    @Test fun cadaOrigemDeRascunhoContaSozinha() {
        assertTrue(temRascunho(listOf(1L), false, 0, "", ""))
        assertTrue(temRascunho(emptyList(), true, 0, "", ""))
        assertTrue(temRascunho(emptyList(), false, 1, "", ""))
        assertTrue(temRascunho(emptyList(), false, 0, "Nome", ""))
        assertTrue(temRascunho(emptyList(), false, 0, "", "9999"))
    }

    @Test fun espacosSozinhosNaoSaoRascunho() {
        assertFalse(temRascunho(emptyList(), false, 0, "  ", " "))
    }
}
