package com.ebd.controle.data.network

import com.ebd.controle.data.BaseBancoTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SyncEngineContratoTest : BaseBancoTest() {
    @Test
    fun exigeAbaDoFundoAntesDeConfirmarSincronizacao() {
        val dados = SyncEngine.interpretar(
            """{"classes":[],"alunos":[],"lancamentosFundo":[]}"""
        )
        assertEquals(0, dados.getJSONArray("lancamentosFundo").length())
    }

    @Test
    fun scriptAntigoNaoEConsideradoSincronizado() {
        val erro = assertThrows(IllegalStateException::class.java) {
            SyncEngine.interpretar("""{"classes":[],"alunos":[]}""")
        }
        assertEquals(
            "Apps Script desatualizado. Atualize o Code.gs para habilitar a sincronização do Fundo EBD.",
            erro.message
        )
    }
}
