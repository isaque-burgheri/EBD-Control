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

/* ----------------------- UI models ----------------------- */
data class AniversarianteUi(
    val nome: String, val classe: String, val dataNascimento: Long,
    val idadeQueFara: Int, val diaSemana: String, val diasAte: Long, val quando: String,
    val telefone: String = "", val alunoId: Long = 0
)
data class ChamadaResumoUi(
    val data: Long, val licao: Int, val presentes: Int, val total: Int, val pct: Float, val oferta: Double
)

/* ===== Modelos do RELATÓRIO DO DIA ===== */
/** Linha por classe num determinado dia. Nas visões "geral" e "por classe" a estrutura é a mesma. */
data class RelDiaLinhaClasse(
    val classeId: Long,
    val classeNome: String,
    val matriculados: Int,
    val presentes: Int,
    val ausentes: Int,
    val visitantes: Int,
    val biblias: Int,
    val revistas: Int,
    val oferta: Double,
    val licao: Int
)
/** Pacote completo do relatório de uma data (dia da aula). */
data class RelDiaUi(
    val data: Long,
    val linhas: List<RelDiaLinhaClasse>
) {
    val matriculados get() = linhas.sumOf { it.matriculados }
    val presentes  get() = linhas.sumOf { it.presentes }
    val ausentes   get() = linhas.sumOf { it.ausentes }
    val visitantes get() = linhas.sumOf { it.visitantes }
    val biblias    get() = linhas.sumOf { it.biblias }
    val revistas   get() = linhas.sumOf { it.revistas }
    val oferta     get() = linhas.sumOf { it.oferta }
    val totalPresentes get() = presentes + visitantes
    val pctPresenca: Float get() = if (matriculados > 0) presentes.toFloat() / matriculados else 0f
}

/* ===== Modelos do RELATÓRIO DO TRIMESTRE =====
 * Agora pivotado: cada COLUNA é uma classe; cada LINHA é uma métrica.
 *  - matriculados = nº atual de membros da classe (cadastro), não soma de aulas.
 *  - demais métricas = soma do trimestre dentro daquela classe.
 *  - visitantes vêm da tabela Visitante (não do campo Chamada.visitantes),
 *    para cobrir os dois fluxos: o cadastrado dentro da Chamada e o cadastrado
 *    pela tela de Visitantes.
 */
data class RelTrimColuna(
    val classeId: Long,
    val classeNome: String,
    val matriculados: Int,
    val presentes: Int,
    val ausentes: Int,
    val visitantes: Int,
    val biblias: Int,
    val revistas: Int,
    val oferta: Double
)
/** Item da lista de aulas do trimestre, usado para clicar e abrir o relatório do dia. */
data class AulaListaUi(
    val data: Long,
    val classesQueLancaram: Int,
    val totalClasses: Int,
    val matriculados: Int,
    val presentes: Int,
    val pct: Float,
    val oferta: Double
)
/** Pacote do relatório do trimestre (uma coluna por classe, com totais). */
data class RelTrimUi(
    val trimestre: Trimestre,
    val colunas: List<RelTrimColuna>
) {
    val totalMatric  get() = colunas.sumOf { it.matriculados }
    val totalAusent  get() = colunas.sumOf { it.ausentes }
    val totalPres    get() = colunas.sumOf { it.presentes }
    val totalVisit   get() = colunas.sumOf { it.visitantes }
    val totalBibl    get() = colunas.sumOf { it.biblias }
    val totalRev     get() = colunas.sumOf { it.revistas }
    val totalOferta  get() = colunas.sumOf { it.oferta }
}
data class VisitanteUi(val visitante: Visitante, val classeNome: String)
data class DashboardState(
    val totalClasses: Int = 0, val totalAlunos: Int = 0,
    val ultimaData: Long? = null, val ultimaPct: Float = 0f,
    val ofertasMes: Double = 0.0, val aniversariantes: List<AniversarianteUi> = emptyList(),
    val visitantesPendentes: Int = 0,
    val emFalta: List<MembroEmFalta> = emptyList()
)
