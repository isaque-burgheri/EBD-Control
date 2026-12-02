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

private fun Application.repo() = (this as EBDApp).repository

/* ----------------------- UI models ----------------------- */
data class AniversarianteUi(
    val nome: String, val classe: String, val dataNascimento: Long,
    val idadeQueFara: Int, val diaSemana: String, val diasAte: Long, val quando: String,
    val telefone: String = ""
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

/* ----------------------- Contribuições dos professores ----------------------- */
/** Um mês do trimestre na linha de um professor. `contribuicao` nulo = ainda não deu. */
data class MesContribuicaoUi(
    val mes: Int,
    val rotulo: String,
    val contribuicao: ContribuicaoProfessor?
) {
    val valor: Double get() = contribuicao?.valor ?: 0.0
    val registrado: Boolean get() = contribuicao != null
}

/** Uma linha da tela: o professor e os três meses do trimestre. */
data class LinhaContribuicaoUi(
    val aluno: Aluno,
    val classeNome: String,
    val meses: List<MesContribuicaoUi>
) {
    val total: Double get() = meses.sumOf { it.valor }
    val mesesPagos: Int get() = meses.count { it.registrado }
}

/** Cabeçalho da tela: o quanto entrou no trimestre e de que forma. */
data class ResumoContribuicoesUi(
    val professores: Int = 0,
    val contribuiram: Int = 0,
    val total: Double = 0.0,
    val emDinheiro: Double = 0.0,
    val emPix: Double = 0.0,
    /** (rótulo do mês, total do mês) para os três meses do trimestre. */
    val porMes: List<Pair<String, Double>> = emptyList()
)

data class ContribuicoesUi(
    val linhas: List<LinhaContribuicaoUi> = emptyList(),
    val resumo: ResumoContribuicoesUi = ResumoContribuicoesUi()
)

/**
 * Ajuda de custo mensal dos professores, por trimestre.
 *
 * Tudo sai de Flows do Room, então marcar alguém como professor na tela de Membros
 * reflete aqui na hora — e desmarcar tira a pessoa da lista sem apagar o que ela já
 * havia contribuído: o histórico continua na tabela e volta a aparecer se ela for
 * remarcada.
 */
class ContribuicoesViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()

    private val _trimestre = MutableStateFlow(Trimestre.atual())
    val trimestre: StateFlow<Trimestre> = _trimestre.asStateFlow()

    val estado: StateFlow<ContribuicoesUi> = combine(
        repo.alunos, repo.classes, repo.contribuicoes, _trimestre
    ) { alunos, classes, contribuicoes, t ->
        val nomeClasse = classes.associate { it.id to it.nome }
        val meses = t.meses()
        val rotulos = t.mesesAbreviados

        // Uma contribuição por professor por mês — é o que o uid determinístico
        // garante. `associateBy` pega a última se algum dia houver repetida.
        val doTrimestre = contribuicoes
            .filter { it.ano == t.ano && it.mes in meses }
            .groupBy { it.alunoId }
            .mapValues { (_, lista) -> lista.associateBy { it.mes } }

        val linhas = alunos
            .filter { it.professor && it.ativo }
            .sortedBy { it.nome }
            .map { a ->
                val doProfessor = doTrimestre[a.id].orEmpty()
                LinhaContribuicaoUi(
                    aluno = a,
                    classeNome = nomeClasse[a.classeId] ?: "",
                    meses = meses.mapIndexed { i, m ->
                        MesContribuicaoUi(m, rotulos[i], doProfessor[m])
                    }
                )
            }

        val lancamentos = linhas.flatMap { l -> l.meses.mapNotNull { it.contribuicao } }
        ContribuicoesUi(
            linhas = linhas,
            resumo = ResumoContribuicoesUi(
                professores = linhas.size,
                contribuiram = linhas.count { it.mesesPagos > 0 },
                total = lancamentos.sumOf { it.valor },
                emDinheiro = lancamentos.filter { it.forma == FORMA_DINHEIRO }.sumOf { it.valor },
                emPix = lancamentos.filter { it.forma == FORMA_PIX }.sumOf { it.valor },
                porMes = meses.mapIndexed { i, m ->
                    rotulos[i] to lancamentos.filter { it.mes == m }.sumOf { it.valor }
                }
            )
        )
    }.stateInDefault(viewModelScope, ContribuicoesUi())

    fun trimestreAnterior() { _trimestre.value = _trimestre.value.anterior() }
    fun trimestreProximo() { _trimestre.value = _trimestre.value.proximo() }

    fun registrar(alunoId: Long, mes: Int, valor: Double, forma: String, data: Long, observacao: String) =
        viewModelScope.launch {
            repo.salvarContribuicao(alunoId, _trimestre.value.ano, mes, valor, forma, data, observacao)
        }

    /** Apaga o lançamento do mês. Valor 0 é o que o repositório entende como remoção. */
    fun remover(alunoId: Long, mes: Int) = viewModelScope.launch {
        repo.salvarContribuicao(alunoId, _trimestre.value.ano, mes, 0.0, FORMA_DINHEIRO, 0L, "")
    }
}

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
                    info.idadeQueFara, info.diaSemana, info.diasAte, quandoLabel(info.diasAte), a.telefone)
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
}

/* ----------------------- Aniversariantes ----------------------- */
class AniversariantesViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()
    val lista: StateFlow<List<AniversarianteUi>> =
        combine(repo.alunos, repo.classes) { alunos, classes ->
            val nomes = classes.associate { it.id to it.nome }
            alunos.filter { it.dataNascimento != null }.mapNotNull { a ->
                try {
                    val info = calcularAniversario(a.dataNascimento!!)
                    AniversarianteUi(a.nome, nomes[a.classeId] ?: "", a.dataNascimento,
                        info.idadeQueFara, info.diaSemana, info.diasAte, quandoLabel(info.diasAte), a.telefone)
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

private fun <T> Flow<T>.stateInDefault(scope: kotlinx.coroutines.CoroutineScope, initial: T) =
    stateIn(scope, SharingStarted.WhileSubscribed(5_000), initial)

/* ----------------------- Configurações ----------------------- */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()
    private val sync = (app as EBDApp).syncManager
    private val backup = (app as EBDApp).backupAutomatico
    private val prefs = app.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)

    private val _isDarkMode = MutableStateFlow(prefs.getBoolean("dark_mode", false))
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _syncUrl = MutableStateFlow(prefs.getString("sync_url", "") ?: "")
    val syncUrl: StateFlow<String> = _syncUrl.asStateFlow()

    private val _autoSync = MutableStateFlow(prefs.getBoolean("auto_sync", true))
    val autoSync: StateFlow<Boolean> = _autoSync.asStateFlow()

    private val _lembrete = MutableStateFlow(com.ebd.controle.lembrete.LembreteChamada.ativo(app))
    val lembrete: StateFlow<Boolean> = _lembrete.asStateFlow()

    fun setLembrete(ligado: Boolean) {
        prefs.edit().putBoolean(com.ebd.controle.lembrete.LembreteChamada.PREF, ligado).apply()
        _lembrete.value = ligado
        com.ebd.controle.lembrete.LembreteChamada.agendar(getApplication())   // religa ou cancela o alarme
    }

    /** Estado e horário da última sincronização vêm direto do SyncManager. */
    val syncStatus: StateFlow<SyncStatus> = sync.status
    val ultimaSync: StateFlow<Long> = sync.ultimaSync

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.edit().putBoolean("dark_mode", enabled).apply()
            _isDarkMode.value = enabled
        }
    }

    fun setSyncUrl(url: String) {
        val limpa = url.trim()
        prefs.edit().putString("sync_url", limpa).apply()
        _syncUrl.value = limpa
    }

    fun setAutoSync(enabled: Boolean) {
        prefs.edit().putBoolean("auto_sync", enabled).apply()
        _autoSync.value = enabled
        if (enabled) sync.aoAbrir()   // ligou: já sincroniza e religa o periódico
    }

    /** Botão "Sincronizar agora": força uma sincronização imediata de mão dupla. */
    fun sincronizar(onResult: (Boolean, String) -> Unit) {
        sync.disparar(manual = true, onResult = onResult)
    }

    /**
     * Apaga TODOS os dados do app (classes, membros, chamadas, finanças,
     * visitantes) deixando o aplicativo "do zero". NÃO mexe nas preferências:
     * a URL da planilha e o tema escolhido permanecem.
     */
    fun resetarApp(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                // Cópia ANTES de apagar. Se ela falhar, nada é apagado.
                val copia = sync.semSincronizar {
                    val c = backup.criar(BackupAutomatico.Tipo.SEGURANCA, "reset")
                    repo.limparTudo()
                    c
                }
                onResult(true, if (copia != null) "App resetado. Uma cópia do que havia foi guardada em Backup e dados."
                               else "App resetado. Não havia dados.")
            } catch (e: Exception) {
                onResult(false, "Nada foi apagado. Falha ao resetar: ${e.message}")
            }
        }
    }
}
