package com.ebd.controle.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class FundoEbdTest : BaseBancoTest() {

    @Test
    fun receitaDespesaEEstornoAtualizamSaldoSemApagarHistorico() = runBlocking {
        val celular = Celular()
        val repo = celular.repo

        repo.salvarLancamentoFundo(
            LancamentoFundo(
                tipo = FUNDO_RECEITA, categoria = "Mantenedores",
                descricao = "Contribuição mensal", valorCentavos = 30000,
                dataCompetencia = 1000, dataLancamento = 1000,
                forma = FUNDO_PIX, origem = "Mantenedor"
            )
        )
        val despesa = LancamentoFundo(
            tipo = FUNDO_DESPESA, categoria = "Revistas",
            descricao = "Revistas do trimestre", valorCentavos = 12500,
            dataCompetencia = 2000, dataLancamento = 2000
        )
        val id = repo.salvarLancamentoFundo(despesa)
        val salvo = celular.db.lancamentoFundoDao().todosIncl().first { it.id == id }

        assertEquals(30000L to 12500L, repo.resumoFundo())
        repo.estornarLancamentoFundo(salvo)
        assertEquals(30000L to 0L, repo.resumoFundo())
        assertNotNull(celular.db.lancamentoFundoDao().porUid(salvo.uid!!))
        assertEquals(true, celular.db.lancamentoFundoDao().porUid(salvo.uid!!)!!.deleted)
    }

    @Test
    fun backupRestauraLancamentosFinanceirosEIdentidadeDeSync() = runBlocking {
        val origem = Celular()
        origem.repo.salvarClasse(Classe(nome = "Adultos"))
        origem.repo.salvarLancamentoFundo(
            LancamentoFundo(
                tipo = FUNDO_RECEITA, categoria = "Doação",
                descricao = "Doação destinada à EBD", valorCentavos = 8750,
                dataCompetencia = 3000, dataLancamento = 4000,
                forma = FUNDO_TRANSFERENCIA, origem = "Família", observacao = "Trimestre"
            )
        )
        val json = exportarBackup(origem.repo)
        val dados = lerBackup(json)
        assertEquals(2, dados.total)

        val destino = Celular()
        destino.repo.restaurarDeBackup(dados)
        val restaurado = destino.db.lancamentoFundoDao().todosIncl().single()
        val original = origem.db.lancamentoFundoDao().todosIncl().single()
        assertEquals(original.uid, restaurado.uid)
        assertEquals(original.updatedAt, restaurado.updatedAt)
        assertEquals(8750L, restaurado.valorCentavos)
        assertEquals(8750L to 0L, destino.repo.resumoFundo())
    }

    @Test
    fun payloadDeSyncIncluiLancamentosDoFundo() = runBlocking {
        val celular = Celular()
        celular.repo.salvarLancamentoFundo(
            LancamentoFundo(
                tipo = FUNDO_RECEITA, categoria = "Oferta",
                descricao = "Oferta especial", valorCentavos = 5000,
                dataCompetencia = 5000, dataLancamento = 5000
            )
        )
        celular.repo.salvarPedidoRevista(
            PedidoRevista(ano = 2027, trimestre = 1, faixaEtaria = "Adultos",
                quantidade = 10, valorUnitarioCentavos = 1200)
        )
        val payload = celular.repo.montarPayloadSync()
        val lista = payload.getJSONArray("lancamentosFundo")
        assertEquals(1, lista.length())
        assertEquals(5000L, lista.getJSONObject(0).getLong("valorCentavos"))
        val pedidos = payload.getJSONArray("pedidosRevistas")
        assertEquals(1, pedidos.length())
        assertEquals(10, pedidos.getJSONObject(0).getInt("quantidade"))
    }
    @Test
    fun backupVersaoQuatroContinuaRestauravelSemLancarMovimentos() = runBlocking {
        val origem = Celular()
        origem.repo.salvarClasse(Classe(nome = "Jovens"))
        val atual = org.json.JSONObject(exportarBackup(origem.repo))
        atual.put("versao", 4)
        atual.remove("lancamentosFundo")

        val legado = lerBackup(atual.toString())
        assertEquals(1, legado.classes.size)
        assertEquals(0, legado.lancamentosFundo.size)
        assertEquals(0, legado.pedidosRevistas.size)
    }

    @Test
    fun pedidoRevistaAvancaDePlanejadoParaPedidoERecebidoEVaiParaBackup() = runBlocking {
        val origem = Celular()
        origem.repo.salvarClasse(Classe(nome = "Adultos"))
        origem.repo.salvarPedidoRevista(
            PedidoRevista(
                ano = 2027, trimestre = 1, faixaEtaria = "Adultos",
                quantidade = 18, valorUnitarioCentavos = 1500,
                fornecedor = "Editora", observacao = "Reservar professores primeiro"
            )
        )
        var pedido = origem.db.pedidoRevistaDao().todosIncl().single()
        assertEquals(PEDIDO_PLANEJADO, pedido.status)
        origem.repo.atualizarStatusPedidoRevista(pedido, PEDIDO_REALIZADO)
        pedido = origem.db.pedidoRevistaDao().porUid(pedido.uid!!)!!
        assertEquals(PEDIDO_REALIZADO, pedido.status)
        origem.repo.atualizarStatusPedidoRevista(pedido, PEDIDO_RECEBIDO)
        pedido = origem.db.pedidoRevistaDao().porUid(pedido.uid!!)!!
        assertEquals(PEDIDO_RECEBIDO, pedido.status)
        assertNotNull(pedido.dataRecebimento)

        val backup = lerBackup(exportarBackup(origem.repo))
        val destino = Celular()
        destino.repo.restaurarDeBackup(backup)
        val restaurado = destino.db.pedidoRevistaDao().todosIncl().single()
        assertEquals(pedido.uid, restaurado.uid)
        assertEquals(PEDIDO_RECEBIDO, restaurado.status)
        assertEquals(18, restaurado.quantidade)
    }

    @Test
    fun backupVersaoCincoContinuaRestauravelSemPedidosDeRevistas() = runBlocking {
        val origem = Celular()
        origem.repo.salvarClasse(Classe(nome = "Adultos"))
        origem.repo.salvarLancamentoFundo(
            LancamentoFundo(
                tipo = FUNDO_RECEITA, categoria = "Oferta", descricao = "Oferta EBD",
                valorCentavos = 2500, dataCompetencia = 7000, dataLancamento = 7000
            )
        )
        val legado = org.json.JSONObject(exportarBackup(origem.repo))
        legado.put("versao", 5)
        legado.remove("pedidosRevistas")
        val dados = lerBackup(legado.toString())
        assertEquals(1, dados.lancamentosFundo.size)
        assertEquals(0, dados.pedidosRevistas.size)
    }

}
