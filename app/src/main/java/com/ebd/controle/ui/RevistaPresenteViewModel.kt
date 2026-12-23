package com.ebd.controle.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ebd.controle.EBDApp
import com.ebd.controle.data.*
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class PeriodoRevista(val ano: Int, val trimestre: Int) {
    val rotulo: String get() = "${trimestre}º trimestre de $ano"
    fun anterior(): PeriodoRevista = if (trimestre == 1) PeriodoRevista(ano - 1, 4) else copy(trimestre = trimestre - 1)
    fun proximo(): PeriodoRevista = if (trimestre == 4) PeriodoRevista(ano + 1, 1) else copy(trimestre = trimestre + 1)

    fun intervalo(): LongRange {
        val inicioMes = (trimestre - 1) * 3 + 1
        val zona = ZoneId.systemDefault()
        val inicio = YearMonth.of(ano, inicioMes).atDay(1).atStartOfDay(zona).toInstant().toEpochMilli()
        val fim = YearMonth.of(ano, inicioMes).plusMonths(3).atDay(1).atStartOfDay(zona).toInstant().toEpochMilli()
        return inicio until fim
    }

    companion object {
        fun atual(): PeriodoRevista {
            val hoje = LocalDate.now()
            return PeriodoRevista(hoje.year, (hoje.monthValue - 1) / 3 + 1)
        }
    }
}

data class AlunoRevistaUi(
    val aluno: Aluno,
    val classe: String,
    val presencas: Int,
    val aulasValidas: Int,
    val elegivel: Boolean,
    val entregue: Boolean,
    val pago: Boolean,
    val professor: Boolean
) {
    val percentual: Int get() = if (aulasValidas == 0) 0 else (presencas * 100 / aulasValidas)
}

data class RevistaPresenteUi(
    val periodo: PeriodoRevista = PeriodoRevista.atual(),
    val alunos: List<AlunoRevistaUi> = emptyList(),
    val professores: List<AlunoRevistaUi> = emptyList(),
    val alunosNovos: Int = 0,
    val alunosRetidos: Int = 0,
    val frequenciaMedia: Int = 0
) {
    val elegiveis: Int get() = alunos.count { it.elegivel }
    val entregues: Int get() = alunos.count { it.entregue }
    val professoresAtendidos: Int get() = professores.count { it.entregue }
}

class RevistaPresenteViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()
    private val periodo = kotlinx.coroutines.flow.MutableStateFlow(PeriodoRevista.atual())
    val periodoAtual: StateFlow<PeriodoRevista> = periodo

    private data class Snapshot(
        val alunos: List<Aluno>, val classes: List<Classe>, val revistas: List<RevistaAluno>,
        val chamadas: List<Chamada>, val presencas: List<Presenca>
    )

    private val snapshot = combine(
        repo.alunos, repo.classes, repo.revistasAlunos, repo.chamadas, repo.presencas
    ) { alunos, classes, revistas, chamadas, presencas ->
        Snapshot(alunos, classes, revistas, chamadas, presencas)
    }

    val estado: StateFlow<RevistaPresenteUi> = combine(snapshot, periodo) { dados, p ->
        val alunos = dados.alunos
        val classes = dados.classes
        val revistas = dados.revistas
        val chamadas = dados.chamadas
        val presencas = dados.presencas
        val intervalo = p.intervalo()
        val intervaloAnterior = p.anterior().intervalo()
        val aulas = chamadas.filter { it.data >= intervalo.first && it.data < intervalo.last + 1 }
        val idsAlunosRegulares = alunos.filter { it.ativo && !it.professor }.map { it.id }.toSet()
        val datasChamada = chamadas.associate { it.id to it.data }
        val idsAulasAtuais = aulas.map { it.id }.toSet()
        val presencasAtuais = presencas.filter {
            it.chamadaId in idsAulasAtuais && it.alunoId in idsAlunosRegulares
        }
        val alunosComPresencaAtual = presencasAtuais.filter { it.presente }.map { it.alunoId }.toSet()
        val idsAulasAnteriores = chamadas.filter {
            it.data >= intervaloAnterior.first && it.data < intervaloAnterior.last + 1
        }.map { it.id }.toSet()
        val alunosComPresencaAnterior = presencas.filter {
            it.presente && it.chamadaId in idsAulasAnteriores && it.alunoId in idsAlunosRegulares
        }.map { it.alunoId }.toSet()
        val primeiraPresencaPorAluno = presencas.filter { it.presente }
            .mapNotNull { pres -> datasChamada[pres.chamadaId]?.let { pres.alunoId to it } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, datas) -> datas.minOrNull() ?: Long.MAX_VALUE }
        val classeNome = classes.associate { it.id to it.nome }
        val revistaPorAluno = revistas.filter { it.ano == p.ano && it.trimestre == p.trimestre }
            .associateBy { it.alunoId }
        val itens = alunos.filter { it.ativo }.map { aluno ->
            val idsAulas = aulas.filter { it.classeId == aluno.classeId }.map { it.id }.toSet()
            val registros = presencas.filter { it.alunoId == aluno.id && it.chamadaId in idsAulas }
            val presentes = registros.count { it.presente }
            val total = registros.size
            val elegivel = elegivelRevistaPresente(presentes, total, professor = aluno.professor)
            val revista = revistaPorAluno[aluno.id]
            AlunoRevistaUi(
                aluno = aluno, classe = classeNome[aluno.classeId].orEmpty(),
                presencas = presentes, aulasValidas = total, elegivel = elegivel,
                entregue = revista?.temRevista == true, pago = revista?.pago == true,
                professor = aluno.professor
            )
        }
        val alunosAtivos = itens.filterNot { it.professor }
        val frequenciaMedia = if (presencasAtuais.isEmpty()) 0
            else (presencasAtuais.count { it.presente } * 100 / presencasAtuais.size)
        RevistaPresenteUi(
            periodo = p,
            alunos = alunosAtivos.sortedBy { it.aluno.nome },
            professores = itens.filter { it.professor }.sortedBy { it.aluno.nome },
            alunosNovos = alunosAtivos.count { primeiraPresencaPorAluno[it.aluno.id]?.let { data -> data >= intervalo.first && data < intervalo.last + 1 } == true },
            alunosRetidos = alunosComPresencaAtual.intersect(alunosComPresencaAnterior).size,
            frequenciaMedia = frequenciaMedia
        )
    }.stateInDefault(viewModelScope, RevistaPresenteUi())

    fun anterior() { periodo.value = periodo.value.anterior() }
    fun proximo() { periodo.value = periodo.value.proximo() }

    fun registrarEntrega(alunoId: Long) = viewModelScope.launch {
        val p = periodo.value
        // Revista gratuita: entregue=true e pago=false.
        repo.marcarRevista(alunoId, p.ano, p.trimestre, temRevista = true, pago = false)
    }
}
