package com.ebd.controle.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.ebd.controle.EBDApp
import com.ebd.controle.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth

/* ----------------------- Dashboard ----------------------- */
class DashboardViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()

    val state: StateFlow<DashboardState> = combine(
        repo.classes, repo.alunos, repo.chamadas, repo.visitantes, repo.presencas
    ) { classes, alunos, chamadas, visit, presencas ->
        val ultima = chamadas.firstOrNull()

        // Ofertas do mês, somadas das chamadas. Antes era o saldo da tabela
        // `financeiro`, que saiu com a tela de Finanças; a oferta lançada na chamada é
        // o único dinheiro que o app registra de fato.
        val mesAtual = try { YearMonth.now() } catch (e: Exception) { null }
        val ofertas = if (mesAtual != null) {
            chamadas.filter {
                try { YearMonth.from(it.data.toLocalDate()) == mesAtual } catch (e: Exception) { false }
            }.sumOf { it.oferta }
        } else 0.0

        val nomesClasse = classes.associate { it.id to it.nome }
        val aniv = alunos.filter { it.dataNascimento != null }.mapNotNull { a ->
            try {
                val info = calcularAniversario(a.dataNascimento!!)
                AniversarianteUi(a.nome, nomesClasse[a.classeId] ?: "", a.dataNascimento,
                    info.idadeQueFara, info.diaSemana, info.diasAte, quandoLabel(info.diasAte), a.telefone, a.id)
            } catch (e: Exception) { null }
        }.filter { it.diasAte <= 30 }.sortedBy { it.diasAte }

        DashboardState(
            totalClasses = classes.size,
            totalAlunos = alunos.size,
            ultimaData = ultima?.data,
            ultimaPct = 0f,
            ofertasMes = ofertas,
            aniversariantes = aniv,
            visitantesPendentes = visit.count { !it.convertido },
            emFalta = membrosComFaltasSeguidas(alunos, classes, chamadas, presencas)
        )
    }.stateInDefault(viewModelScope, DashboardState())

    fun salvarTelefone(alunoId: Long, telefone: String) {
        viewModelScope.launch { repo.salvarTelefone(alunoId, telefone.trim()) }
    }
}

/* ----------------------- Aniversariantes ----------------------- */
class AniversariantesViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()

    fun salvarTelefone(alunoId: Long, telefone: String) {
        viewModelScope.launch { repo.salvarTelefone(alunoId, telefone.trim()) }
    }
    val lista: StateFlow<List<AniversarianteUi>> =
        combine(repo.alunos, repo.classes) { alunos, classes ->
            val nomes = classes.associate { it.id to it.nome }
            alunos.filter { it.dataNascimento != null }.mapNotNull { a ->
                try {
                    val info = calcularAniversario(a.dataNascimento!!)
                    AniversarianteUi(a.nome, nomes[a.classeId] ?: "", a.dataNascimento,
                        info.idadeQueFara, info.diaSemana, info.diasAte, quandoLabel(info.diasAte), a.telefone, a.id)
                } catch (e: Exception) {
                    null
                }
            }.sortedBy { it.diasAte }
        }.stateInDefault(viewModelScope, emptyList())
}

private fun quandoLabel(dias: Long): String = when {
    dias == 0L -> "Hoje"
    dias <= 7 -> "Esta semana"
    dias <= 31 -> "Este mês"
    else -> "—"
}
