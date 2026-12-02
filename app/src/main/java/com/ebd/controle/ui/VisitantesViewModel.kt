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

/* ----------------------- Visitantes ----------------------- */
class VisitantesViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()
    val classes = repo.classes.stateInDefault(viewModelScope, emptyList())
    val lista: StateFlow<List<VisitanteUi>> =
        combine(repo.visitantes, repo.classes) { vis, classes ->
            val nomes = classes.associate { it.id to it.nome }
            vis.map { VisitanteUi(it, it.classeId?.let { id -> nomes[id] } ?: "") }
        }.stateInDefault(viewModelScope, emptyList())

    fun salvar(v: Visitante) = viewModelScope.launch { repo.salvarVisitante(v) }
    fun deletar(v: Visitante) = viewModelScope.launch { repo.deletarVisitante(v) }
    fun converter(v: Visitante, classeId: Long) = viewModelScope.launch {
        repo.converterVisitanteEmAluno(v, classeId)
    }
}
