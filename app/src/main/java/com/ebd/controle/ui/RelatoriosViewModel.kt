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

/* ----------------------- Relatórios ----------------------- */
class RelatoriosViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()

    /** Lista de classes ativas (para o filtro). */
    val classes = repo.classes.stateInDefault(viewModelScope, emptyList())

    /** Trimestre selecionado. Inicia no atual. */
    private val _trimestre = MutableStateFlow(Trimestre.atual())
    val trimestre: StateFlow<Trimestre> = _trimestre.asStateFlow()

    /** Classe selecionada para filtrar. `null` = visão geral (todas somadas). */
    private val _classeId = MutableStateFlow<Long?>(null)
    val classeId: StateFlow<Long?> = _classeId.asStateFlow()

    /** Lista de aulas do trimestre selecionado (uma entrada por DATA, agregada). */
    private val _aulas = MutableStateFlow<List<AulaListaUi>>(emptyList())
    val aulas: StateFlow<List<AulaListaUi>> = _aulas.asStateFlow()

    /** Relatório do trimestre selecionado (formato CPAD). */
    private val _relTrim = MutableStateFlow<RelTrimUi?>(null)
    val relTrim: StateFlow<RelTrimUi?> = _relTrim.asStateFlow()

    /** Relatório do dia atualmente aberto (quando o usuário clica numa aula). */
    private val _relDia = MutableStateFlow<RelDiaUi?>(null)
    val relDia: StateFlow<RelDiaUi?> = _relDia.asStateFlow()

    init { recarregar() }

    fun selecionarTrimestre(t: Trimestre) { _trimestre.value = t; recarregar() }
    fun trimestreAnterior() = selecionarTrimestre(_trimestre.value.anterior())
    fun trimestreProximo()  = selecionarTrimestre(_trimestre.value.proximo())
    fun selecionarClasse(id: Long?) { _classeId.value = id; recarregar() }

    /** Recalcula a lista de aulas e o relatório do trimestre conforme filtros. */
    // Dispatchers.Default: o agrupamento e a ordenação abaixo somam centenas de ms
    // num trimestre cheio, e viewModelScope roda em Main por padrão.
    private fun recarregar() = viewModelScope.launch(Dispatchers.Default) {
        val t = _trimestre.value
        val filtroClasse = _classeId.value
        val noTrim: (Long) -> Boolean = { it in t.inicioMillis() until t.fimExclusivoMillis() }

        // Lista de classes consideradas (todas, ou só a filtrada)
        val todasClasses = repo.listarClasses()
        val classesAtivas = if (filtroClasse == null) todasClasses
                            else todasClasses.filter { it.id == filtroClasse }

        // Todos os alunos ativos (para contar "matriculados" por classe — número atual)
        val matriculadosPorClasse: Map<Long, Int> = classesAtivas.associate { c ->
            c.id to repo.listarAlunosPorClasse(c.id).size
        }

        // Chamadas do trimestre (respeitando filtro de classe)
        val chamadasTrim = repo.listarTodasChamadas()
            .filter { noTrim(it.data) }
            .filter { filtroClasse == null || it.classeId == filtroClasse }

        // Pré-calcula presenças/bíblias/revistas por chamada. Uma consulta para o
        // trimestre inteiro: antes era uma por chamada, em série.
        data class Agg(val pres: Int, val bibl: Int, val rev: Int)
        val presencasPorChamada = repo.presencasDasChamadas(chamadasTrim.map { it.id })
        val porChamada: Map<Long, Agg> = chamadasTrim.associate { ch ->
            val presencas = presencasPorChamada[ch.id].orEmpty()
            ch.id to Agg(
                pres = presencas.count { it.presente },
                bibl = presencas.count { it.biblia && it.presente },
                rev  = presencas.count { it.revista && it.presente }
            )
        }

        // Visitantes do trimestre (vem da TABELA visitantes — cobre os dois fluxos:
        // os cadastrados via Chamada e os cadastrados via tela Visitantes)
        val visitantesTrim = repo.listarVisitantes()
            .filter { noTrim(it.data) }
            .filter { filtroClasse == null || it.classeId == filtroClasse }

        // -------- LISTA DE AULAS (continua agrupada por data) --------
        val totalClassesQueExistem = if (filtroClasse == null) todasClasses.size else 1
        val agrupado = chamadasTrim.groupBy { it.data }.toSortedMap()
        _aulas.value = agrupado.map { (data, chamadasDoDia) ->
            // matriculados na lista de aulas = soma dos matriculados das classes
            // que lançaram naquela data (visão do dia, não estado total)
            val mat = chamadasDoDia.sumOf { matriculadosPorClasse[it.classeId] ?: 0 }
            val pres = chamadasDoDia.sumOf { porChamada[it.id]?.pres ?: 0 }
            val oferta = chamadasDoDia.sumOf { it.oferta }
            AulaListaUi(
                data = data,
                classesQueLancaram = chamadasDoDia.size,
                totalClasses = totalClassesQueExistem,
                matriculados = mat,
                presentes = pres,
                pct = if (mat > 0) pres.toFloat() / mat else 0f,
                oferta = oferta
            )
        }

        // -------- RELATÓRIO DO TRIMESTRE (pivot por CLASSE) --------
        _relTrim.value = RelTrimUi(
            trimestre = t,
            colunas = classesAtivas.sortedBy { it.nome }.map { c ->
                val chamadasDaClasse = chamadasTrim.filter { it.classeId == c.id }
                val matric = matriculadosPorClasse[c.id] ?: 0
                val presentes = chamadasDaClasse.sumOf { porChamada[it.id]?.pres ?: 0 }
                val ausentesSoma = chamadasDaClasse.sumOf { ch ->
                    val matriculadosNaData = matric  // estado atual; aproximação
                    val p = porChamada[ch.id]?.pres ?: 0
                    (matriculadosNaData - p).coerceAtLeast(0)
                }
                val biblias = chamadasDaClasse.sumOf { porChamada[it.id]?.bibl ?: 0 }
                val revistas = chamadasDaClasse.sumOf { porChamada[it.id]?.rev ?: 0 }
                val oferta = chamadasDaClasse.sumOf { it.oferta }
                val visitantesClasse = visitantesTrim.count { it.classeId == c.id }
                RelTrimColuna(
                    classeId = c.id,
                    classeNome = c.nome,
                    matriculados = matric,
                    presentes = presentes,
                    ausentes = ausentesSoma,
                    visitantes = visitantesClasse,
                    biblias = biblias,
                    revistas = revistas,
                    oferta = oferta
                )
            }
        )
    }

    /** Carrega o relatório detalhado de UMA aula (data específica), respeitando o filtro de classe. */
    fun abrirRelatorioDia(data: Long) = viewModelScope.launch(Dispatchers.Default) {
        val filtroClasse = _classeId.value
        val nomes = repo.listarClasses().associate { it.id to it.nome }
        val chamadasDoDia = repo.listarTodasChamadas()
            .filter { it.data == data }
            .filter { filtroClasse == null || it.classeId == filtroClasse }

        // Visitantes contados da TABELA visitantes, igual ao relatório do trimestre.
        // Antes esta tela usava o contador `Chamada.visitantes`, acumulado na tela de
        // Chamada, e as duas telas mostravam números diferentes para o mesmo domingo.
        val visitantesDoDia = repo.listarVisitantes()
            .filter { it.data == data }
            .filter { filtroClasse == null || it.classeId == filtroClasse }
            .groupingBy { it.classeId }
            .eachCount()

        val presencasPorChamada = repo.presencasDasChamadas(chamadasDoDia.map { it.id })
        val linhas = chamadasDoDia.map { ch ->
            val presencas = presencasPorChamada[ch.id].orEmpty()
            val matric = presencas.size
            val pres = presencas.count { it.presente }
            val bibl = presencas.count { it.biblia && it.presente }
            val rev  = presencas.count { it.revista && it.presente }
            RelDiaLinhaClasse(
                classeId = ch.classeId,
                classeNome = nomes[ch.classeId] ?: "—",
                matriculados = matric,
                presentes = pres,
                ausentes = matric - pres,
                visitantes = visitantesDoDia[ch.classeId] ?: 0,
                biblias = bibl,
                revistas = rev,
                oferta = ch.oferta,
                licao = ch.licao
            )
        }.sortedBy { it.classeNome }
        _relDia.value = RelDiaUi(data = data, linhas = linhas)
    }

    fun fecharRelatorioDia() { _relDia.value = null }
}
