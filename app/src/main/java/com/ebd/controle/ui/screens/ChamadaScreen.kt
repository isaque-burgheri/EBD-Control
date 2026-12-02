package com.ebd.controle.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.ebd.controle.EBDApp
import com.ebd.controle.data.SyncStatus
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ebd.controle.data.Chamada
import com.ebd.controle.data.Presenca
import com.ebd.controle.data.Visitante
import com.ebd.controle.data.formatarData
import com.ebd.controle.data.domingoDaChamada
import com.ebd.controle.ui.ChamadaViewModel
import com.ebd.controle.ui.components.DateField
import com.ebd.controle.ui.components.Dropdown
import com.ebd.controle.ui.components.ConfirmarAcao
import com.ebd.controle.ui.components.MarcaToggle
import com.ebd.controle.ui.components.EfeitoPixel
import com.ebd.controle.ui.theme.Azul
import kotlinx.coroutines.launch

/*
 * Savers para o estado do formulário sobreviver à recriação da Activity (rotação,
 * mudança de tema do sistema, morte de processo em segundo plano). Sem eles, girar o
 * celular no meio de uma chamada de 25 alunos apagava tudo — e o AndroidManifest não
 * declara `configChanges`, então a recriação acontece mesmo.
 *
 * Tudo é serializado como String porque é o que o Bundle guarda sem cerimônia.
 */
private fun bit(b: Boolean) = if (b) '1' else '0'

private val marcasSaver = listSaver<SnapshotStateMap<Long, Marca>, String>(
    save = { mapa -> mapa.map { (id, m) -> "$id|${bit(m.presente)}${bit(m.biblia)}${bit(m.revista)}" } },
    restore = { itens ->
        mutableStateMapOf<Long, Marca>().apply {
            itens.forEach { linha ->
                val id = linha.substringBefore('|').toLongOrNull() ?: return@forEach
                val f = linha.substringAfter('|')
                if (f.length == 3) put(id, Marca(f[0] == '1', f[1] == '1', f[2] == '1'))
            }
        }
    }
)

/** Troca de classe ou de data pedida enquanto há rascunho: espera a confirmação. */
private sealed interface TrocaDeChamada {
    data class Classe(val id: Long) : TrocaDeChamada
    data class Data(val millis: Long) : TrocaDeChamada

    fun aplicar(definirClasse: (Long) -> Unit, definirData: (Long) -> Unit) = when (this) {
        is Classe -> definirClasse(id)
        is Data -> definirData(millis)
    }
}

/**
 * Nome e telefone viram duas entradas seguidas da lista, em vez de um campo só com
 * separador: qualquer caractere escolhido como separador pode aparecer num nome ou
 * num telefone, e aí o par volta partido.
 */
private val visitantesSaver = listSaver<SnapshotStateList<Pair<String, String>>, String>(
    save = { lista -> lista.flatMap { listOf(it.first, it.second) } },
    restore = { itens ->
        mutableStateListOf<Pair<String, String>>().apply {
            itens.chunked(2).forEach { par ->
                if (par.size == 2) add(par[0] to par[1])
            }
        }
    }
)

private val tocadosSaver = listSaver<SnapshotStateList<Long>, Long>(
    save = { it.toList() },
    restore = { mutableStateListOf<Long>().apply { addAll(it) } }
)

@Composable
fun ChamadaScreen() {
    val vm: ChamadaViewModel = viewModel()
    val classes by vm.classes.collectAsStateWithLifecycle()
    val alunos by vm.alunos.collectAsStateWithLifecycle()
    val chamadaExistente by vm.chamadaExistente.collectAsStateWithLifecycle()
    val presencasExistentes by vm.presencasExistentes.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    // Conta quantas vezes a chamada foi salva nesta tela; cada incremento toca o efeito em pixel.
    var festa by remember { mutableIntStateOf(0) }

    // A classe é guardada pelo id, não pela posição na lista: `classes` vem de um Flow
    // vivo e reordena por nome quando o sync traz uma classe nova. Com índice, a tela
    // trocava de classe sozinha no meio de uma chamada.
    var classeId by rememberSaveable { mutableStateOf<Long?>(null) }
    var data by rememberSaveable { mutableStateOf(domingoDaChamada()) }
    var licao by rememberSaveable { mutableStateOf("") }
    var oferta by rememberSaveable { mutableStateOf("") }
    // Lição e oferta só viram "rascunho" depois que a pessoa mexe nelas; o que vem de uma
    // chamada já gravada não conta, e não pode sobrescrever o que ela digitou.
    var licaoEditada by rememberSaveable { mutableStateOf(false) }
    var ofertaEditada by rememberSaveable { mutableStateOf(false) }
    val camposEditados = licaoEditada || ofertaEditada
    val salvando by vm.salvando.collectAsStateWithLifecycle()
    val resultado by vm.resultado.collectAsStateWithLifecycle()
    var trocaPedida by remember { mutableStateOf<TrocaDeChamada?>(null) }
    val marcas = rememberSaveable(saver = marcasSaver) { mutableStateMapOf<Long, Marca>() }
    var confirmarExcluir by rememberSaveable { mutableStateOf(false) }

    // Alunos cujo chip o usuário tocou nesta sessão de edição. O que ele marcou tem
    // precedência sobre o que chega do banco — ver o efeito de reconciliação abaixo.
    val tocados = rememberSaveable(saver = tocadosSaver) { mutableStateListOf<Long>() }

    // visitantes adicionados nesta chamada (nome, telefone)
    val visitantesNovos = rememberSaveable(saver = visitantesSaver) { mutableStateListOf<Pair<String, String>>() }
    var visNome by rememberSaveable { mutableStateOf("") }
    var visTel by rememberSaveable { mutableStateOf("") }

    val classeIdx = classes.indexOfFirst { it.id == classeId }.coerceAtLeast(0)
    val editando = chamadaExistente != null

    // Escolhe a primeira classe no começo, e se a classe atual for removida remotamente.
    // Com a lista ainda vazia (ViewModel novo ao voltar para a aba) a classe atual é mantida.
    LaunchedEffect(classes) {
        classeId = classeEscolhida(classeId, classes)
    }

    // Zerar o formulário é decisão de troca de contexto, não de recomposição. Guardar o
    // contexto já carregado evita que a restauração após rotação caia aqui e apague o
    // que o rememberSaveable acabou de devolver.
    var contextoCarregado by rememberSaveable { mutableStateOf<String?>(null) }
    val contextoAtual = "$classeId|$data"

    LaunchedEffect(contextoAtual) {
        if (contextoCarregado != contextoAtual) {
            // Outra classe ou outro domingo: o rascunho inteiro é do contexto antigo.
            marcas.clear()
            tocados.clear()
            visitantesNovos.clear()
            visNome = ""; visTel = ""
            licao = ""; oferta = ""; licaoEditada = false; ofertaEditada = false
            contextoCarregado = contextoAtual
        }
        classeId?.let { vm.carregar(it, data) }
    }

    // Reconcilia com o banco preservando o que o usuário já marcou. A versão anterior
    // fazia `marcas.clear()` aqui: qualquer reemissão do Room — um sync a cada 15 min, ou
    // o outro professor salvando a mesma chamada — apagava as marcações em andamento.
    LaunchedEffect(alunos, presencasExistentes) {
        // Ver ChamadaRascunho.kt: lista de alunos ainda vazia não muda nada.
        val novas = reconciliarMarcas(marcas.toMap(), tocados.toList(), alunos, presencasExistentes)
        marcas.keys.retainAll(novas.keys)
        marcas.putAll(novas)
    }

    // Pré-preenche lição e oferta a partir da chamada carregada
    LaunchedEffect(chamadaExistente) {
        // O que a pessoa digitou, campo a campo, não é sobrescrito.
        val ch = chamadaExistente
        if (!licaoEditada) licao = if (ch != null && ch.licao > 0) ch.licao.toString() else ""
        if (!ofertaEditada) oferta = if (ch != null && ch.oferta > 0.0) ofertaParaTexto(ch.oferta) else ""
    }

    // O desfecho do salvamento chega pelo ViewModel, então vale mesmo que a tela tenha sido
    // recriada (rotação) no meio: quem limpa o rascunho é a composição que está viva agora.
    LaunchedEffect(resultado) {
        val r = resultado ?: return@LaunchedEffect
        vm.resultadoVisto()
        if (r.erro != null) {
            // Nada foi gravado e o rascunho continua na tela.
            scope.launch {
                snackbar.showSnackbar(
                    "Não foi possível salvar: ${r.erro.message ?: "erro desconhecido"}. " +
                        "Suas marcações continuam aqui; tente de novo."
                )
            }
            return@LaunchedEffect
        }
        scope.launch { snackbar.showSnackbar(if (r.eraEdicao) "Chamada atualizada!" else "Chamada salva!") }
        // Saiu da tela durante o salvamento e voltou em outra classe ou data: o rascunho
        // atual não é o que foi salvo e não pode ser limpo por esse resultado.
        if (r.classeId != classeId || r.data != data) return@LaunchedEffect
        festa++ // só visual: toca o efeito, não mexe nos dados
        visitantesNovos.clear()
        visNome = ""; visTel = ""
        licaoEditada = false; ofertaEditada = false
        // Salvo, o banco volta a ser a verdade: solta a precedência dos toques para o
        // recarregamento abaixo valer.
        tocados.clear()
        vm.carregar(r.classeId, r.data) // recarrega já com o que foi salvo
    }

    val rascunhoPendente = temRascunho(tocados.toList(), camposEditados, visitantesNovos.size, visNome, visTel)
    val pedirTroca = { troca: TrocaDeChamada ->
        if (salvando) Unit
        else if (rascunhoPendente) trocaPedida = troca else troca.aplicar({ classeId = it }, { data = it })
    }

    val presentes = marcas.values.count { it.presente }
    val total = alunos.size

    val salvarAgora: () -> Unit = salvarAgora@{
                    val cid = classeId ?: return@salvarAgora
                    if (visNome.isBlank() && visTel.isNotBlank()) {
                        scope.launch {
                            snackbar.showSnackbar("Há um telefone de visitante sem nome. Preencha o nome ou apague o telefone.")
                        }
                        return@salvarAgora
                    }
                    // Nome digitado e ainda sem o "+" também é visitante: antes se perdia
                    // em silêncio ao salvar.
                    val extra = if (visNome.isNotBlank()) listOf(visNome.trim() to visTel.trim()) else emptyList()
                    val novos = visitantesNovos.toList() + extra
                    // Parte da chamada existente em vez de montar uma nova: o
                    // formulário não tem campo de dízimos, e um objeto novo traria
                    // 0.0 que o sync espalharia para os outros aparelhos.
                    val chamada = (chamadaExistente ?: Chamada(classeId = cid, data = data)).copy(
                        classeId = cid, data = data,
                        licao = licao.toIntOrNull() ?: 0,
                        oferta = oferta.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        visitantes = chamadaExistente?.visitantes ?: 0 // o repositório recontando pelas linhas
                    )
                    val presencas = alunos.map {
                        val mk = marcas[it.id] ?: Marca(false, false, false)
                        Presenca(chamadaId = 0, alunoId = it.id,
                            presente = mk.presente, biblia = mk.biblia, revista = mk.revista)
                    }
                    val visitantes = novos.map {
                        Visitante(nome = it.first, telefone = it.second, data = data, classeId = cid)
                    }
                    vm.salvar(
                        chamada, presencas, visitantes, eraEdicao = editando,
                        alunosAlterados = tocados.toSet(), licaoEditada = licaoEditada, ofertaEditada = ofertaEditada
                    )
    }

    val rascunhoSujo = rascunhoPendente
    val syncManager = (LocalContext.current.applicationContext as EBDApp).syncManager
    val statusSync by syncManager.status.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        // Contador e botão de salvar sempre à vista: com 25 nomes na lista, o botão ficava lá embaixo.
        bottomBar = {
            if (classes.isNotEmpty()) BarraDaChamada(
                presentes = presentes, total = total, editando = editando, salvando = salvando,
                naoSalvo = rascunhoSujo, statusSync = statusSync, onSalvar = salvarAgora
            )
        }
    ) { p ->
        if (classes.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp)) { Text("Crie uma classe e membros primeiro.") }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(p).padding(horizontal = 12.dp)) {
            item {
                Spacer(Modifier.height(8.dp))
                Dropdown("Classe", classes.map { it.nome }, classeIdx,
                    { idx -> classes.getOrNull(idx)?.let { pedirTroca(TrocaDeChamada.Classe(it.id)) } })
                Spacer(Modifier.height(8.dp))
                DateField("Data da aula", data, onPick = { pedirTroca(TrocaDeChamada.Data(it)) })
                if (editando) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Editando a chamada de ${formatarData(data)} — ajuste as marcações e toque em Atualizar.",
                            Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(licao, { licao = it; licaoEditada = true }, label = { Text("Lição") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(oferta, { oferta = it; ofertaEditada = true }, label = { Text("Oferta (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f))
                }

                // ---------- Visitantes ----------
                Spacer(Modifier.height(12.dp))
                Card(shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PersonAdd, null, tint = Azul)
                            Spacer(Modifier.width(8.dp))
                            Text("Visitantes de hoje", fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(visNome, { visNome = it }, label = { Text("Nome") },
                                singleLine = true, modifier = Modifier.weight(1.2f))
                            OutlinedTextField(visTel, { visTel = it }, label = { Text("Telefone") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true, modifier = Modifier.weight(1f))
                            FilledIconButton(onClick = {
                                if (visNome.isNotBlank()) {
                                    visitantesNovos.add(visNome.trim() to visTel.trim())
                                    visNome = ""; visTel = ""
                                }
                            }) { Icon(Icons.Filled.Add, "Adicionar visitante") }
                        }
                        visitantesNovos.forEachIndexed { i, v ->
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("• ${v.first}${if (v.second.isNotBlank()) " — ${v.second}" else ""}",
                                    Modifier.weight(1f))
                                IconButton(onClick = { visitantesNovos.removeAt(i) }) {
                                    Icon(Icons.Filled.Close, "Remover")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$presentes", style = MaterialTheme.typography.displaySmall)
                    Spacer(Modifier.width(8.dp))
                    Text("de $total presentes", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 6.dp))
                }
                if (total > 0) {
                    val todosPresentes = presentes == total
                    OutlinedButton(
                        onClick = {
                            // Marca (ou desmarca) todos de uma vez; cada um conta como "tocado".
                            alunos.forEach { a ->
                                val atual = marcas[a.id] ?: Marca(false, false, false)
                                if (atual.presente == todosPresentes) {
                                    marcas[a.id] = atual.copy(presente = !todosPresentes)
                                    if (a.id !in tocados) tocados.add(a.id)
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(if (todosPresentes) "Desmarcar todos" else "Marcar todos presentes") }
                }
                Text("P = presente   B = trouxe a Bíblia   R = trouxe a revista",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
            }

            items(alunos, key = { it.id }) { a ->
                val m = marcas[a.id] ?: Marca(false, false, false)
                // Registrar o toque é o que protege a marcação de ser sobrescrita pela
                // próxima reemissão do banco.
                val marcar = { nova: Marca ->
                    marcas[a.id] = nova
                    if (a.id !in tocados) tocados.add(a.id)
                }
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(a.nome, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        MarcaToggle("P", m.presente, "${a.nome}: presente") { marcar(m.copy(presente = !m.presente)) }
                        MarcaToggle("B", m.biblia, "${a.nome}: trouxe a Bíblia") { marcar(m.copy(biblia = !m.biblia)) }
                        MarcaToggle("R", m.revista, "${a.nome}: trouxe a revista") { marcar(m.copy(revista = !m.revista)) }
                    }
                }
            }

            item {
                Spacer(Modifier.height(16.dp))
                if (editando) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { confirmarExcluir = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.DeleteOutline, null); Spacer(Modifier.width(8.dp))
                        Text("Excluir chamada")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }

        trocaPedida?.let { troca ->
            ConfirmarAcao(
                titulo = "Trocar sem salvar?",
                texto = "Há marcações, visitantes ou valores digitados que ainda não foram salvos. " +
                    "Trocar de classe ou de data descarta tudo isso.",
                rotuloConfirmar = "Descartar e trocar",
                onConfirmar = {
                    trocaPedida = null
                    troca.aplicar({ classeId = it }, { data = it })
                },
                onCancelar = { trocaPedida = null }
            )
        }

        if (confirmarExcluir) {
            AlertDialog(
                onDismissRequest = { confirmarExcluir = false },
                icon = { Icon(Icons.Filled.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                title = { Text("Excluir esta chamada?") },
                text = {
                    Text(
                        "A chamada de ${formatarData(data)} e as presenças registradas nela serão " +
                            "removidas (a oferta lançada também). Não dá pra desfazer."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        confirmarExcluir = false
                        vm.excluirChamada {
                            scope.launch { snackbar.showSnackbar("Chamada excluída.") }
                        }
                    }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { confirmarExcluir = false }) { Text("Cancelar") } }
            )
        }
    }
    EfeitoPixel(festa)
    }
}

/** Mostra a oferta sem ".0" quando for valor inteiro. */
private fun ofertaParaTexto(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

/** Rodapé fixo da chamada: quantos estão presentes, se há algo sem salvar e o botão de salvar. */
@Composable
private fun BarraDaChamada(
    presentes: Int, total: Int, editando: Boolean, salvando: Boolean,
    naoSalvo: Boolean, statusSync: SyncStatus, onSalvar: () -> Unit
) {
    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$presentes de $total presentes", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f))
                val aviso = when {
                    salvando -> "Salvando..."
                    naoSalvo -> "Ainda não salvo"
                    statusSync == SyncStatus.SINCRONIZANDO -> "Sincronizando..."
                    statusSync == SyncStatus.ERRO -> "Sem sincronizar (salvo no celular)"
                    else -> ""
                }
                if (aviso.isNotEmpty()) Text(aviso, style = MaterialTheme.typography.bodySmall,
                    color = if (naoSalvo) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Button(
                enabled = !salvando,
                onClick = onSalvar,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.Save, null); Spacer(Modifier.width(8.dp))
                Text(if (editando) "Atualizar Chamada" else "Finalizar Chamada", fontWeight = FontWeight.Bold)
            }
        }
    }
}
