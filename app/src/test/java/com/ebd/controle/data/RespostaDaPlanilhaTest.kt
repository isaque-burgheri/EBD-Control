package com.ebd.controle.data

import com.ebd.controle.data.network.SyncEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Uma resposta que não é o que o script devolve NUNCA pode virar "Sincronizado com sucesso":
 * o app registraria a última sincronização e o usuário acreditaria que está tudo na nuvem.
 */
class RespostaDaPlanilhaTest : BaseBancoTest() {   // Robolectric: org.json real

    private fun erro(corpo: String) =
        assertThrows(IllegalStateException::class.java) { SyncEngine.interpretar(corpo) }.message.orEmpty()

    @Test fun corpoVazioEhErro() { erro("") }
    @Test fun corpoEmBrancoEhErro() { erro("   \n") }
    @Test fun paginaHtmlEhErro() { assertTrue(erro("<html>login</html>").contains("URL")) }
    @Test fun jsonVazioEhErro() { erro("{}") }
    @Test fun jsonDeOutroServicoEhErro() { erro("""{"status":"fine"}""") }
    @Test fun okSemDadosEhErro() { erro("""{"ok":true}""") }
    @Test fun dadosSemAsTabelasEhErro() { erro("""{"ok":true,"dados":{"x":1}}""") }

    @Test
    fun erroDoScriptChegaComAMensagemDele() {
        assertEquals("A planilha está ocupada", erro("""{"ok":false,"erro":"A planilha está ocupada"}"""))
    }

    @Test
    fun respostaDoPostEhAceita() {
        val d = SyncEngine.interpretar("""{"ok":true,"dados":{"classes":[],"alunos":[],"lancamentosFundo":[],"pedidosRevistas":[]}}""")
        assertTrue(d.has("alunos"))
    }

    @Test
    fun respostaDoGetEhAceita() {
        assertTrue(SyncEngine.interpretar("""{"classes":[],"alunos":[],"lancamentosFundo":[],"pedidosRevistas":[]}""").has("classes"))
    }
}
