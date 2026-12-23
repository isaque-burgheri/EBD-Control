package com.ebd.controle.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import com.ebd.controle.data.formatarData
import com.ebd.controle.data.*
import com.ebd.controle.ui.FundoEbdViewModel
import com.ebd.controle.ui.components.DateField
import java.text.NumberFormat
import java.util.Locale
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private fun dinheiro(centavos: Long): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(centavos / 100.0)

@Composable
fun FundoEbdScreen() {
    val vm: FundoEbdViewModel = viewModel()
    val estado by vm.estado.collectAsStateWithLifecycle()
    var dialogo by remember { mutableStateOf(false) }
    var estornar by remember { mutableStateOf<LancamentoFundo?>(null) }
    var filtro by remember { mutableStateOf("TODOS") }
    var periodoFiltro by remember { mutableStateOf("TODOS") }
    val contexto = LocalContext.current
    val zona = remember { ZoneId.systemDefault() }
    val hoje = remember { LocalDate.now() }
    val inicioMes = remember { YearMonth.from(hoje).atDay(1).atStartOfDay(zona).toInstant().toEpochMilli() }
    val inicioTrimestre = remember {
        YearMonth.of(hoje.year, ((hoje.monthValue - 1) / 3) * 3 + 1)
            .atDay(1).atStartOfDay(zona).toInstant().toEpochMilli()
    }
    val visiveis = estado.lancamentos.filter { l ->
        val tipoOk = filtro == "TODOS" || l.tipo == filtro
        val periodoOk = when (periodoFiltro) {
            "MES" -> l.dataCompetencia >= inicioMes
            "TRIMESTRE" -> l.dataCompetencia >= inicioTrimestre
            else -> true
        }
        tipoOk && periodoOk
    }
    val receitasVisiveis = visiveis.filter { it.tipo == FUNDO_RECEITA }.sumOf { it.valorCentavos }
    val despesasVisiveis = visiveis.filter { it.tipo == FUNDO_DESPESA }.sumOf { it.valorCentavos }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text("Saldo disponível", style = MaterialTheme.typography.labelLarge)
                    Text(dinheiro(estado.saldo), style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Receitas", style = MaterialTheme.typography.labelMedium)
                            Text(dinheiro(estado.receitas), fontWeight = FontWeight.SemiBold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Despesas", style = MaterialTheme.typography.labelMedium)
                            Text(dinheiro(estado.despesas), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Button(onClick = { dialogo = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Novo lançamento")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Extrato", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = {
                    val relatorio = buildString {
                        appendLine("PRESTAÇÃO DE CONTAS — FUNDO EBD")
                        appendLine("Período: ${when (periodoFiltro) { "MES" -> "Este mês"; "TRIMESTRE" -> "Este trimestre"; else -> "Todo o histórico" }}")
                        appendLine("Receitas: ${dinheiro(receitasVisiveis)}")
                        appendLine("Despesas: ${dinheiro(despesasVisiveis)}")
                        appendLine("Resultado do período: ${dinheiro(receitasVisiveis - despesasVisiveis)}")
                        appendLine()
                        appendLine("RESUMO POR CATEGORIA")
                        visiveis.groupBy { it.categoria }.toSortedMap().forEach { (categoria, itens) ->
                            val receitas = itens.filter { it.tipo == FUNDO_RECEITA }.sumOf { it.valorCentavos }
                            val despesas = itens.filter { it.tipo == FUNDO_DESPESA }.sumOf { it.valorCentavos }
                            appendLine("$categoria | Receitas: ${dinheiro(receitas)} | Despesas: ${dinheiro(despesas)}")
                        }
                        appendLine()
                        appendLine("LANÇAMENTOS")
                        visiveis.forEach {
                            appendLine("${if (it.tipo == FUNDO_RECEITA) "RECEITA" else "DESPESA"} | ${formatarData(it.dataCompetencia)} | ${it.categoria} | ${it.descricao} | ${dinheiro(it.valorCentavos)}")
                        }
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Prestação de contas — Fundo EBD")
                        putExtra(Intent.EXTRA_TEXT, relatorio)
                    }
                    contexto.startActivity(Intent.createChooser(intent, "Compartilhar prestação de contas"))
                }) { Icon(Icons.Default.Share, "Compartilhar prestação de contas") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filtro == "TODOS", onClick = { filtro = "TODOS" }, label = { Text("Todos") })
                FilterChip(selected = filtro == FUNDO_RECEITA, onClick = { filtro = FUNDO_RECEITA }, label = { Text("Receitas") })
                FilterChip(selected = filtro == FUNDO_DESPESA, onClick = { filtro = FUNDO_DESPESA }, label = { Text("Despesas") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = periodoFiltro == "TODOS", onClick = { periodoFiltro = "TODOS" }, label = { Text("Todo o histórico") })
                FilterChip(selected = periodoFiltro == "MES", onClick = { periodoFiltro = "MES" }, label = { Text("Este mês") })
                FilterChip(selected = periodoFiltro == "TRIMESTRE", onClick = { periodoFiltro = "TRIMESTRE" }, label = { Text("Este trimestre") })
            }
        }
        if (estado.lancamentos.isEmpty()) {
            item {
                Text("Nenhum lançamento registrado. Receitas e despesas do Fundo EBD aparecerão aqui.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
        } else if (visiveis.isEmpty()) {
            item {
                Text("Nenhum lançamento encontrado com estes filtros.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            items(visiveis, key = { it.uid ?: it.id.toString() }) { l ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (l.tipo == FUNDO_RECEITA) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = null,
                            tint = if (l.tipo == FUNDO_RECEITA) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(l.descricao, fontWeight = FontWeight.SemiBold)
                            Text("${l.categoria} • ${formatarData(l.dataCompetencia)} • ${l.forma} • ${l.origem}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                (if (l.tipo == FUNDO_RECEITA) "+" else "−") + dinheiro(l.valorCentavos),
                                fontWeight = FontWeight.Bold,
                                color = if (l.tipo == FUNDO_RECEITA) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            IconButton(onClick = { estornar = l }) {
                                Icon(Icons.Default.DeleteOutline, "Estornar lançamento")
                            }
                        }
                    }
                }
            }
        }
    }

    if (dialogo) {
        NovoLancamentoDialog(
            onFechar = { dialogo = false },
            onSalvar = { tipo, categoria, descricao, valor, forma, origem, obs, data ->
                val salvo = vm.salvar(tipo, categoria, descricao, valor, forma, origem, obs, data)
                if (salvo) dialogo = false
                salvo
            }
        )
    }
    estornar?.let { alvo ->
        AlertDialog(
            onDismissRequest = { estornar = null },
            title = { Text("Estornar lançamento?") },
            text = { Text("O registro será marcado como estornado e continuará preservado no histórico e na sincronização.") },
            confirmButton = {
                TextButton(onClick = { vm.estornar(alvo); estornar = null }) { Text("Estornar") }
            },
            dismissButton = { TextButton(onClick = { estornar = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun NovoLancamentoDialog(
    onFechar: () -> Unit,
    onSalvar: (String, String, String, String, String, String, String, Long) -> Boolean
) {
    var tipo by remember { mutableStateOf(FUNDO_RECEITA) }
    var categoria by remember { mutableStateOf("") }
    var descricao by remember { mutableStateOf("") }
    var valor by remember { mutableStateOf("") }
    var forma by remember { mutableStateOf(FUNDO_DINHEIRO) }
    var origem by remember { mutableStateOf("") }
    var observacao by remember { mutableStateOf("") }
    var dataCompetencia by remember { mutableStateOf(hojeMillis()) }
    var erro by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Novo lançamento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tipo == FUNDO_RECEITA, onClick = { tipo = FUNDO_RECEITA }, label = { Text("Receita") })
                    FilterChip(selected = tipo == FUNDO_DESPESA, onClick = { tipo = FUNDO_DESPESA }, label = { Text("Despesa") })
                }
                OutlinedTextField(categoria, { categoria = it }, label = { Text("Categoria") }, singleLine = true)
                val categoriasSugeridas = if (tipo == FUNDO_RECEITA)
                    listOf("Mantenedores", "Ofertas EBD", "Doações", "Patrocínio de classe", "Campanha trimestral")
                else listOf("Revistas de alunos", "Revistas de professores", "Material didático", "Frete", "Outros")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categoriasSugeridas.forEach { sugestao ->
                        FilterChip(selected = categoria == sugestao, onClick = { categoria = sugestao },
                            label = { Text(sugestao) })
                    }
                }
                OutlinedTextField(descricao, { descricao = it }, label = { Text("Descrição") }, singleLine = true)
                OutlinedTextField(valor, { valor = it }, label = { Text("Valor (ex.: 25,00)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                DateField("Data de competência", dataCompetencia, onPick = { dataCompetencia = it })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = forma == FUNDO_DINHEIRO, onClick = { forma = FUNDO_DINHEIRO }, label = { Text("Dinheiro") })
                    FilterChip(selected = forma == FUNDO_PIX, onClick = { forma = FUNDO_PIX }, label = { Text("Pix") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = forma == FUNDO_TRANSFERENCIA, onClick = { forma = FUNDO_TRANSFERENCIA }, label = { Text("Transferência") })
                    FilterChip(selected = forma == FUNDO_OUTRO, onClick = { forma = FUNDO_OUTRO }, label = { Text("Outro") })
                }
                OutlinedTextField(origem, { origem = it }, label = { Text("Origem / destinatário") }, singleLine = true)
                OutlinedTextField(observacao, { observacao = it }, label = { Text("Observação") }, minLines = 2)
                if (erro) Text("Confira o valor, a categoria e a descrição.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = categoria.isNotBlank() && descricao.isNotBlank() && valor.isNotBlank(),
                onClick = { onSalvar(tipo, categoria, descricao, valor, forma, origem, observacao, dataCompetencia).also { erro = !it } }
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } }
    )
}
