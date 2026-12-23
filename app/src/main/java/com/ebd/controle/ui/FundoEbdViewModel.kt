package com.ebd.controle.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ebd.controle.EBDApp
import com.ebd.controle.data.*
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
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

    val estado: StateFlow<FundoUi> = repo.lancamentosFundo.map { itens ->
        FundoUi(
            lancamentos = itens,
            receitas = itens.filter { it.tipo == FUNDO_RECEITA }.sumOf { it.valorCentavos },
            despesas = itens.filter { it.tipo == FUNDO_DESPESA }.sumOf { it.valorCentavos }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FundoUi())

    fun salvar(
        tipo: String, categoria: String, descricao: String, valor: String,
        forma: String, origem: String, observacao: String, dataCompetencia: Long
    ): Boolean {
        val texto = valor.trim().replace("R$", "").replace(" ", "")
        val normalizado = if (texto.contains(",")) texto.replace(".", "").replace(",", ".") else texto
        val centavos = normalizado.toBigDecimalOrNull()
            ?.movePointRight(2)?.setScale(0, java.math.RoundingMode.HALF_UP)
            ?.let { runCatching { it.longValueExact() }.getOrNull() } ?: return false
        if (centavos <= 0L || categoria.isBlank() || descricao.isBlank()) return false
        viewModelScope.launch {
            repo.salvarLancamentoFundo(
                LancamentoFundo(
                    tipo = tipo, categoria = categoria.trim(), descricao = descricao.trim(),
                    valorCentavos = centavos, dataCompetencia = dataCompetencia,
                    dataLancamento = System.currentTimeMillis(), forma = forma,
                    origem = origem.trim(), observacao = observacao.trim()
                )
            )
        }
        return true
    }

    fun estornar(lancamento: LancamentoFundo) = viewModelScope.launch {
        repo.estornarLancamentoFundo(lancamento)
    }
}
