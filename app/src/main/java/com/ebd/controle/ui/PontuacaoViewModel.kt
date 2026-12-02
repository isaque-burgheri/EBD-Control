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

/* ----------------------- Pontuação ----------------------- */
/** Estado de marcação de um aluno na tela de pontos (id do critério -> quantidade marcada). */
data class AlunoPontosUi(
    val aluno: Aluno,
    val marcas: Map<Long, Int>,   // criterioId -> quantidade (0/ausente = não marcado)
    val total: Int
)
/** Linha do ranking: aluno + total de pontos no período + nº de faltas (desempate). */
data class RankingLinhaUi(
    val aluno: Aluno,
    val classeNome: String,
    val pontos: Int,
    val faltas: Int
)

/* Rascunho da aba "Marcar pontos".
 *
 * Antes cada toque num chip gravava no banco na hora. Como o SyncManager observa o
 * Room e dispara a sincronização pouco depois de qualquer gravação, marcar presença,
 * pontualidade e Bíblia em sequência virava uma rajada de gravações — e qualquer pausa
 * no meio da marcação mandava o banco inteiro para a planilha, com a aula do dia ainda
 * pela metade. Agora a tela acumula tudo em memória, igual à Chamada, e só grava quando
 * o professor toca em "Salvar pontuação".
 *
 * O rascunho mora no SavedStateHandle e não num campo comum porque o ViewModel desta
 * aba morre ao trocar de item na barra inferior (popUpTo com saveState) — sem isso,
 * sair para "Membros" e voltar apagaria marcações ainda não gravadas.
 */
private const val CHAVE_CLASSE = "pontuacao_classe"
private const val CHAVE_DATA = "pontuacao_data"
private const val CHAVE_RASCUNHO = "pontuacao_rascunho"

/** O que o banco tinha quando o rascunho começou: serve de base para mesclar (PontuacaoRascunho.kt). */
private const val CHAVE_BASE = "pontuacao_base"

/** alunoId -> (criterioId -> quantidade). Ausente do mapa = não marcado. */
private typealias Marcacoes = Map<Long, Map<Long, Int>>

/** Serializa como "aluno:criterio:qtd;aluno:criterio:qtd" — o Bundle guarda String sem cerimônia. */
private fun Marcacoes.serializar(): String = buildString {
    this@serializar.forEach { (alunoId, marcas) ->
        marcas.forEach { (criterioId, qtd) ->
            if (qtd > 0) {
                if (isNotEmpty()) append(';')
                append(alunoId).append(':').append(criterioId).append(':').append(qtd)
            }
        }
    }
}

private fun String.desserializarMarcacoes(): Marcacoes {
    if (isBlank()) return emptyMap()
    val mapa = HashMap<Long, MutableMap<Long, Int>>()
    split(';').forEach { item ->
        val partes = item.split(':')
        if (partes.size != 3) return@forEach
        val alunoId = partes[0].toLongOrNull() ?: return@forEach
        val criterioId = partes[1].toLongOrNull() ?: return@forEach
        val qtd = partes[2].toIntOrNull() ?: return@forEach
        if (qtd > 0) mapa.getOrPut(alunoId) { HashMap() }[criterioId] = qtd
    }
    return mapa
}

/** Quantos lançamentos o rascunho mudaria se fosse gravado agora. */
private fun contarDiferencas(salvas: Marcacoes, rascunho: Marcacoes): Int {
    var n = 0
    (salvas.keys + rascunho.keys).forEach { alunoId ->
        val antes = salvas[alunoId].orEmpty()
        val depois = rascunho[alunoId].orEmpty()
        (antes.keys + depois.keys).forEach { criterioId ->
            if ((antes[criterioId] ?: 0) != (depois[criterioId] ?: 0)) n++
        }
    }
    return n
}

class PontuacaoViewModel(
    app: Application,
    private val estado: SavedStateHandle
) : AndroidViewModel(app) {
    private val repo = app.repo()

    val classes = repo.classes.stateInDefault(viewModelScope, emptyList())
    val criterios = repo.criterios.stateInDefault(viewModelScope, emptyList())

    /* ---- Marcação rápida (por classe + data) ---- */
    // Classe e data acompanham o rascunho no SavedStateHandle: um rascunho restaurado
    // sobre outra classe ou outro domingo lançaria os pontos no lugar errado.
    val classeId: StateFlow<Long?> = estado.getStateFlow<Long?>(CHAVE_CLASSE, null)
    val data: StateFlow<Long> = estado.getStateFlow(CHAVE_DATA, hojeMillis())

    /** Marcações como estão no banco para a classe+data atual. */
    private val _marcasSalvas = MutableStateFlow<Marcacoes>(emptyMap())

    /** Marcações em edição, ainda não gravadas. */
    private val rascunho: StateFlow<String> = estado.getStateFlow(CHAVE_RASCUNHO, "")

    private val _alunosDaClasse = MutableStateFlow<List<Aluno>>(emptyList())
    private var jobCarga: Job? = null

    /**
     * O total exibido sai do rascunho, não do banco: o professor precisa ver o efeito do
     * toque antes de salvar. A conta serve aos dois tipos de critério, porque a
     * quantidade de um critério de toque único é sempre 1 — a mesma que o repositório
     * usa ao gravar.
     */
    val alunos: StateFlow<List<AlunoPontosUi>> =
        combine(_alunosDaClasse, rascunho, criterios) { lista, bruto, crits ->
            val valor = crits.associate { it.id to it.pontos }
            val marcado = bruto.desserializarMarcacoes()
            lista.map { a ->
                val marcas = marcado[a.id].orEmpty()
                AlunoPontosUi(a, marcas, marcas.entries.sumOf { (cid, q) -> (valor[cid] ?: 0) * q })
            }
        }.stateInDefault(viewModelScope, emptyList())

    /** Nº de lançamentos ainda não gravados (0 = tela em dia com o banco). */
    val pendentes: StateFlow<Int> =
        combine(_marcasSalvas, rascunho) { salvas, bruto ->
            contarDiferencas(salvas, bruto.desserializarMarcacoes())
        }.stateInDefault(viewModelScope, 0)

    fun setClasse(id: Long?) {
        if (id == classeId.value) return
        estado[CHAVE_CLASSE] = id
        recarregarMarcacao()
    }

    fun setData(d: Long) {
        if (d == data.value) return
        estado[CHAVE_DATA] = d
        recarregarMarcacao()
    }

    /**
     * (Re)carrega os alunos da classe/data e o que já está gravado naquele dia. Por
     * padrão o rascunho volta a ser igual ao banco; [preservarRascunho] mantém o que
     * está em edição — usado ao voltar da pilha de navegação e quando só o catálogo de
     * critérios mudou.
     */
    fun recarregarMarcacao(preservarRascunho: Boolean = false) {
        // Uma carga por vez: trocar de data duas vezes seguidas deixava duas leituras
        // correndo juntas, e a mais lenta escrevia por cima do rascunho da mais nova.
        jobCarga?.cancel()
        jobCarga = viewModelScope.launch { carregarMarcacao(preservarRascunho) }
    }

    private suspend fun carregarMarcacao(preservarRascunho: Boolean) {
        val cid = classeId.value
        if (cid == null) {
            _alunosDaClasse.value = emptyList()
            _marcasSalvas.value = emptyMap()
            if (!preservarRascunho) estado[CHAVE_RASCUNHO] = ""
            estado[CHAVE_BASE] = ""
            return
        }
        val d = data.value
        val lista = repo.listarAlunosPorClasse(cid)
        val salvas: Marcacoes = lista.associate { a ->
            a.id to repo.pontosDoAlunoNaData(a.id, d).associate { it.criterioId to it.quantidade }
        }.filterValues { it.isNotEmpty() }
        _alunosDaClasse.value = lista
        _marcasSalvas.value = salvas
        if (preservarRascunho) {
            // Três versões: a base (banco quando o rascunho começou), o rascunho e o banco de
            // agora. O que a pessoa não tocou acompanha o banco; o que tocou fica. Sem base
            // guardada, as células MARCADAS no rascunho contam como dela; uma desmarcada que o
            // banco tem volta a aparecer (só acontece com rascunho de antes de existir a base).
            val base = (estado.get<String>(CHAVE_BASE) ?: "").desserializarMarcacoes()
            estado[CHAVE_RASCUNHO] = mesclarRascunho(base, rascunho.value.desserializarMarcacoes(), salvas).serializar()
        } else {
            estado[CHAVE_RASCUNHO] = salvas.serializar()
        }
        estado[CHAVE_BASE] = salvas.serializar()
    }

    /**
     * Marca/desmarca um critério no RASCUNHO. Nada é gravado nem sincronizado aqui: é só
     * estado de tela, e por isso não precisa de corrotina.
     * quantidade <= 0 remove a marcação (toggle off).
     */
    fun marcar(alunoId: Long, criterio: CriterioPontuacao, quantidade: Int) {
        val qtd = when {
            quantidade <= 0 -> 0
            criterio.porQuantidade -> quantidade
            else -> 1
        }
        val atual = rascunho.value.desserializarMarcacoes()
        val doAluno = atual[alunoId].orEmpty().toMutableMap()
        if (qtd == 0) doAluno.remove(criterio.id) else doAluno[criterio.id] = qtd
        estado[CHAVE_RASCUNHO] = (atual + (alunoId to doAluno)).serializar()
    }

    /** Alterna um critério de toque único (presença, pontualidade...). */
    fun alternar(alunoId: Long, criterio: CriterioPontuacao, marcadoAgora: Boolean) =
        marcar(alunoId, criterio, if (marcadoAgora) 1 else 0)

    /** Devolve o rascunho ao que está gravado, descartando o que foi marcado. */
    fun descartarRascunho() {
        estado[CHAVE_RASCUNHO] = _marcasSalvas.value.serializar()
    }

    /**
     * Grava o rascunho de uma vez só e devolve quantos lançamentos mudaram.
     *
     * Escreve apenas as diferenças: linha não tocada não tem `updatedAt` mexido e não
     * viaja de novo para a planilha. A sincronização acontece sozinha depois desta
     * rajada de gravações, como na tela de Chamada.
     */
    fun salvarPontuacao(onDone: (Int) -> Unit) = viewModelScope.launch {
        val d = data.value
        val salvas = _marcasSalvas.value
        val desejadas = rascunho.value.desserializarMarcacoes()
        // Do repositório, e não do StateFlow: `criterios` para de coletar quando a tela
        // sai de foco e voltaria vazio, engolindo as gravações.
        val porId = repo.listarCriterios().associateBy { it.id }
        var gravados = 0
        (salvas.keys + desejadas.keys).forEach { alunoId ->
            val antes = salvas[alunoId].orEmpty()
            val depois = desejadas[alunoId].orEmpty()
            (antes.keys + depois.keys).forEach { criterioId ->
                val qtdAntes = antes[criterioId] ?: 0
                val qtdDepois = depois[criterioId] ?: 0
                if (qtdAntes == qtdDepois) return@forEach
                val criterio = porId[criterioId] ?: return@forEach
                repo.marcarPonto(alunoId, criterio, d, qtdDepois)
                gravados++
            }
        }
        // Espera a releitura: o diálogo de troca de classe salva e muda de contexto no
        // mesmo toque, e as duas cargas não podem correr juntas.
        jobCarga?.cancelAndJoin()
        carregarMarcacao(preservarRascunho = false)
        onDone(gravados)
    }

    /* ---- Critérios (catálogo editável) ---- */
    fun salvarCriterio(c: CriterioPontuacao) = viewModelScope.launch {
        repo.salvarCriterio(c)
        // Mexer no catálogo não pode apagar a marcação em andamento.
        recarregarMarcacao(preservarRascunho = true)
    }
    fun deletarCriterio(c: CriterioPontuacao) = viewModelScope.launch { repo.deletarCriterio(c) }

    /* ---- Ranking / relatório ---- */
    private val _trimestre = MutableStateFlow(Trimestre.atual())
    val trimestre: StateFlow<Trimestre> = _trimestre.asStateFlow()

    private val _classeRankingId = MutableStateFlow<Long?>(null)
    val classeRankingId: StateFlow<Long?> = _classeRankingId.asStateFlow()

    private val _ranking = MutableStateFlow<List<RankingLinhaUi>>(emptyList())
    val ranking: StateFlow<List<RankingLinhaUi>> = _ranking.asStateFlow()

    fun setTrimestreRanking(t: Trimestre) { _trimestre.value = t; recarregarRanking() }
    fun setClasseRanking(id: Long?) { _classeRankingId.value = id; recarregarRanking() }

    /** Soma os pontos do período por aluno e conta faltas (para desempate). */
    fun recarregarRanking() = viewModelScope.launch(Dispatchers.Default) {
        val t = _trimestre.value
        val ini = t.inicioMillis(); val fim = t.fimExclusivoMillis()
        val filtro = _classeRankingId.value
        val nomes = repo.listarClasses().associate { it.id to it.nome }
        val alunos = repo.listarTodosAlunos().filter { it.ativo }
            .filter { filtro == null || it.classeId == filtro }

        val pontosPorAluno = repo.pontosDoPeriodo(ini, fim)
            .groupBy { it.alunoId }
            .mapValues { (_, l) -> l.sumOf { it.pontos } }

        // Faltas = chamadas da classe no período em que o aluno constava ausente.
        val chamadas = repo.listarTodasChamadas().filter { it.data in ini until fim }
        val faltasPorAluno = HashMap<Long, Int>()
        repo.presencasDasChamadas(chamadas.map { it.id }).values.flatten().forEach { p ->
            if (!p.presente) faltasPorAluno[p.alunoId] = (faltasPorAluno[p.alunoId] ?: 0) + 1
        }

        _ranking.value = alunos.map { a ->
            RankingLinhaUi(
                aluno = a,
                classeNome = nomes[a.classeId] ?: "",
                pontos = pontosPorAluno[a.id] ?: 0,
                faltas = faltasPorAluno[a.id] ?: 0
            )
        }.sortedWith(compareByDescending<RankingLinhaUi> { it.pontos }.thenBy { it.faltas }.thenBy { it.aluno.nome })
    }

    init {
        recarregarRanking()
        // Volta de rotação ou da pilha de navegação: repovoa a lista de alunos sem
        // encostar no rascunho que o SavedStateHandle acabou de devolver.
        if (classeId.value != null) recarregarMarcacao(preservarRascunho = true)
    }
}
