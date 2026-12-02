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

/* ----------------------- Chamada ----------------------- */
class ChamadaViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()
    val classes = repo.classes.stateInDefault(viewModelScope, emptyList())

    private val _alunos = MutableStateFlow<List<Aluno>>(emptyList())
    val alunos: StateFlow<List<Aluno>> = _alunos

    // Chamada já existente para a classe+data selecionada (null = chamada nova)
    private val _chamadaExistente = MutableStateFlow<Chamada?>(null)
    val chamadaExistente: StateFlow<Chamada?> = _chamadaExistente.asStateFlow()

    // Presenças já registradas nessa chamada (para pré-marcar os alunos ao editar)
    private val _presencasExistentes = MutableStateFlow<List<Presenca>>(emptyList())
    val presencasExistentes: StateFlow<List<Presenca>> = _presencasExistentes.asStateFlow()

    fun carregarAlunos(classeId: Long) = viewModelScope.launch {
        _alunos.value = repo.listarAlunosPorClasse(classeId)
    }

    /**
     * Carrega os alunos da classe e, se já existir uma chamada para essa
     * classe+data, traz a chamada e suas presenças para edição.
     */
    fun carregar(classeId: Long, data: Long) = viewModelScope.launch {
        _alunos.value = repo.listarAlunosPorClasse(classeId)
        val ch = repo.buscarChamada(classeId, data)
        _chamadaExistente.value = ch
        _presencasExistentes.value = ch?.let { repo.presencasDaChamada(it.id) } ?: emptyList()
    }

    /** Resultado de um salvamento. O estado vive aqui, e não na tela, para sobreviver à rotação. */
    data class ResultadoSalvar(val classeId: Long, val data: Long, val eraEdicao: Boolean, val erro: Throwable?)

    private val _salvando = MutableStateFlow(false)
    val salvando: StateFlow<Boolean> = _salvando.asStateFlow()

    private val _resultado = MutableStateFlow<ResultadoSalvar?>(null)
    val resultado: StateFlow<ResultadoSalvar?> = _resultado.asStateFlow()

    /** A tela já tratou o resultado atual. */
    fun resultadoVisto() { _resultado.value = null }

    /**
     * Grava tudo numa transação, uma de cada vez (toque duplo é ignorado). O desfecho chega
     * por [resultado]: a tela limpa o rascunho só se deu certo, e o mantém se falhou.
     */
    fun salvar(
        chamada: Chamada, presencas: List<Presenca>, visitantes: List<Visitante>, eraEdicao: Boolean,
        alunosAlterados: Set<Long>, licaoEditada: Boolean, ofertaEditada: Boolean
    ) {
        if (_salvando.value) return
        _salvando.value = true
        viewModelScope.launch {
            val erro = try {
                repo.salvarChamadaCompleta(chamada, presencas, visitantes, alunosAlterados, licaoEditada, ofertaEditada)
                null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                e
            } finally {
                _salvando.value = false
            }
            _resultado.value = ResultadoSalvar(chamada.classeId, chamada.data, eraEdicao, erro)
        }
    }

    /** Exclui a chamada carregada (junto das presenças e da oferta vinculada). */
    fun excluirChamada(onDone: () -> Unit) = viewModelScope.launch {
        _chamadaExistente.value?.let { repo.deletarChamada(it) }
        _chamadaExistente.value = null
        _presencasExistentes.value = emptyList()
        onDone()
    }
}
