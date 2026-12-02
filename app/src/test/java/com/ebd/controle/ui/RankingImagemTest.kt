package com.ebd.controle.ui

import com.ebd.controle.data.BaseBancoTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RankingImagemTest : BaseBancoTest() {   // Robolectric: Bitmap e Canvas de verdade

    private val ranking = listOf("Pessoa A" to 30, "Pessoa B" to 20, "Pessoa C" to 0)

    @Test fun comNomesMostraOsNomes() {
        assertEquals(listOf("Pessoa A", "Pessoa B"), linhasDaImagem(ranking, ocultarNomes = false).map { it.nome })
    }

    @Test fun ocultandoNomesNenhumNomeSobra() {
        val l = linhasDaImagem(ranking, ocultarNomes = true)
        assertTrue(l.none { it.nome.contains("Pessoa") })
        assertEquals(listOf(30, 20), l.map { it.pontos })     // posição e pontos continuam
        assertEquals(listOf(1, 2), l.map { it.posicao })
    }

    @Test fun quemTemZeroPontoNaoEntra() {
        assertFalse(linhasDaImagem(ranking, false).any { it.pontos == 0 })
    }

    @Test fun limitaOTamanhoDaImagem() {
        val muitos = (1..40).map { "Pessoa $it" to 100 - it }
        assertEquals(LIMITE_DA_IMAGEM, linhasDaImagem(muitos, false).size)
    }

    @Test fun imagemTemLarguraFixaEAlturaProporcionalAsLinhas() {
        val duas = desenharRanking("Classe Teste", "4º trimestre de 2026", linhasDaImagem(ranking, false))
        val quinze = desenharRanking("Classe Teste", "4º trimestre de 2026",
            linhasDaImagem((1..15).map { "Pessoa $it" to 100 - it }, false))
        assertEquals(1080, duas.width)
        assertTrue(quinze.height > duas.height)
    }

    @Test fun rankingVazioAindaGeraUmaImagemValida() {
        val b = desenharRanking("Classe Teste", "4º trimestre de 2026", emptyList())
        assertTrue(b.width > 0 && b.height > 0)
    }
}
