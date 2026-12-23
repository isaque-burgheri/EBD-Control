package com.ebd.controle.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ebd.controle.EBDApp
import com.ebd.controle.data.*
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FundoUi(
    val lancamentos: List<LancamentoFundo> = emptyList(),
    val receitas: Long = 0L,
    val despesas: Long = 0L
) {
    val saldo: Long get() = receitas - despesas
}

class FundoEbdViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()

    val estado: StateFlow<FundoUi> = combine(repo.lancamentosFundo) { listas ->
        val itens = listas.first()
        FundoUi(
            lancamentos = itens,
            receitas = itens.filter { it.tipo == FUNDO_RECEITA }.sumOf { it.valorCentavos },
            despesas = itens.filter { it.tipo == FUNDO_DESPESA }.sumOf { it.valorCentavos }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FundoUi())

    fun salvar(
        tipo: String, categoria: String, descricao: String, valor: String,
        forma: String, origem: String, observacao: String
    ) = viewModelScope.launch {
        val centavos = valor.trim().replace(".", "").replace(",", ".").toBigDecimalOrNull()
            ?.movePointRight(2)?.toLong() ?: throw IllegalArgumentException("Valor inválido.")
        repo.salvarLancamentoFundo(
            LancamentoFundo(
                tipo = tipo, categoria = categoria.trim(), descricao = descricao.trim(),
                valorCentavos = centavos, dataCompetencia = System.currentTimeMillis(),
                dataLancamento = System.currentTimeMillis(), forma = forma,
                origem = origem.trim(), observacao = observacao.trim()
            )
        )
    }

    fun estornar(lancamento: LancamentoFundo) = viewModelScope.launch {
        repo.estornarLancamentoFundo(lancamento)
    }
}
