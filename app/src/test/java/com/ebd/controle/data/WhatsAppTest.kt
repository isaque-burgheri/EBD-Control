package com.ebd.controle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhatsAppTest {
    private val esperado = "https://wa.me/5511912345678"

    @Test fun formatosComunsDigitadosPelasPessoas() {
        listOf("(11) 91234-5678", "11912345678", "011 91234-5678", "+55 11 91234-5678", "55 (11) 91234 5678", " 11.91234.5678 ")
            .forEach { assertEquals(it, esperado, linkWhatsApp(it)) }
    }

    @Test fun telefoneFixoDeOitoDigitos() = assertEquals("https://wa.me/551133334444", linkWhatsApp("(11) 3333-4444"))

    @Test fun numeroInvalidoNaoViraLink() {
        listOf("", "   ", "abc", "1234", "91234-5678", "(11) 81234-5678", "+1 202 555 0100", "11912345678999")
            .forEach { assertNull(it, linkWhatsApp(it)) }
    }

    @Test fun mensagemVaiCodificadaEsemSinalDeMais() {
        assertEquals("$esperado?text=Ol%C3%A1%2C%20Pessoa%20Teste%21", linkWhatsApp("11912345678", "Olá, Pessoa Teste!"))
    }

    @Test fun mensagemEmBrancoNaoAdicionaTexto() = assertEquals(esperado, linkWhatsApp("11912345678", "  "))
}
