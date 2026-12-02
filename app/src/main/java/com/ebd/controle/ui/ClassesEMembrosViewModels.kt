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

/* ----------------------- Classes ----------------------- */
class ClassesViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()
    val classes = repo.classes.stateInDefault(viewModelScope, emptyList())
    fun salvar(c: Classe) = viewModelScope.launch { repo.salvarClasse(c) }
    /** Pede a exclusão: [aoRecusar] recebe quantos membros ainda estão na classe. */
    fun deletar(c: Classe, aoRecusar: (Int) -> Unit) = viewModelScope.launch {
        if (!repo.deletarClasse(c)) aoRecusar(repo.membrosDaClasse(c.id))
    }

    fun membros(c: Classe, aoContar: (Int) -> Unit) = viewModelScope.launch { aoContar(repo.membrosDaClasse(c.id)) }
}

/* ----------------------- Alunos ----------------------- */
class AlunosViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()
    val classes = repo.classes.stateInDefault(viewModelScope, emptyList())
    val alunos = repo.alunos.stateInDefault(viewModelScope, emptyList())
    fun salvar(a: Aluno) = viewModelScope.launch { repo.salvarAluno(a) }
    fun deletar(a: Aluno) = viewModelScope.launch { repo.deletarAluno(a) }

    /* --- Revista do trimestre (substitui a tela de Revistas) --- */

    private val _trimestre = MutableStateFlow(Trimestre.atual())
    val trimestre: StateFlow<Trimestre> = _trimestre.asStateFlow()

    /** alunoId -> situação no trimestre selecionado. */
    val revistas: StateFlow<Map<Long, RevistaAluno>> =
        combine(repo.revistasAlunos, _trimestre) { todas, t ->
            todas.filter { it.ano == t.ano && it.trimestre == t.numero }
                .associateBy { it.alunoId }
        }.stateInDefault(viewModelScope, emptyMap())

    fun trimestreAnterior() { _trimestre.value = _trimestre.value.anterior() }
    fun trimestreProximo() { _trimestre.value = _trimestre.value.proximo() }

    fun marcarRevista(alunoId: Long, temRevista: Boolean, pago: Boolean) =
        viewModelScope.launch {
            val t = _trimestre.value
            // Pagar sem ter a revista não faz sentido: marcar "pago" implica "tem".
            repo.marcarRevista(alunoId, t.ano, t.numero, temRevista || pago, pago)
        }
}
