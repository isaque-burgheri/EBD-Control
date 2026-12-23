package com.ebd.controle.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ebd.controle.data.*
import com.ebd.controle.ui.AlunoRevistaUi
import com.ebd.controle.ui.RevistaPresenteViewModel
import java.text.NumberFormat
import java.util.Locale

private fun dinheiroRevista(centavos: Long): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(centavos / 100.0)

@Composable
fun RevistaPresenteScreen() {
    val vm: RevistaPresenteViewModel = viewModel()
    val estado by vm.estado.collectAsStateWithLifecycle()
    val periodo by vm.periodoAtual.collectAsStateWithLifecycle()
    var novoPedido by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = vm::anterior) { Icon(Icons.Default.ChevronLeft, "Trimestre anterior") }
                Text(periodo.rotulo, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                IconButton(onClick = vm::proximo) { Icon(Icons.Default.ChevronRight, "Próximo trimestre") }
            }
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Revista Presente", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("A frequência incentiva; o acolhimento é a nossa marca.",
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        IndicadorRevista("Elegíveis", estado.elegiveis.toString(), Modifier.weight(1f))
                        IndicadorRevista("Entregues", estado.entregues.toString(), Modifier.weight(1f))
                        IndicadorRevista("Professores", estado.professores.size.toString(), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        IndicadorRevista("Novos", estado.alunosNovos.toString(), Modifier.weight(1f))
                        IndicadorRevista("Permanência", estado.alunosRetidos.toString(), Modifier.weight(1f))
                        IndicadorRevista("Frequência", "${estado.frequenciaMedia}%", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Cobertura da gratuidade: ${estado.entregues}/${estado.alunos.size} alunos (${estado.coberturaGratuidade}%).",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Planejamento inicial: reservar ${estado.professores.size} revistas para professores e até ${estado.elegiveis} para alunos.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Novos = primeira presença registrada no trimestre. Permanência = alunos com presença neste e no trimestre anterior.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Text("Professores — reserva prioritária", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Todos recebem gratuitamente, independentemente da frequência. Reserve estas revistas antes da distribuição aos alunos.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (estado.professores.isEmpty()) {
            item { Text("Nenhum professor marcado no cadastro de membros.") }
        } else {
            items(estado.professores, key = { "prof-${it.aluno.id}" }) { item ->
                CartaoRevista(item, onEntrega = { vm.registrarEntrega(item.aluno.id) }, professor = true)
            }
        }
        item {
            Text("Alunos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Critério inicial: pelo menos 80% de presença nas aulas válidas do trimestre. Cada ausência conta normalmente. A apuração é privada e não cria ranking.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (estado.alunos.isEmpty()) {
            item { Text("Nenhum aluno ativo cadastrado.") }
        } else {
            items(estado.alunos, key = { it.aluno.id }) { item ->
                CartaoRevista(item, onEntrega = { vm.registrarEntrega(item.aluno.id) })
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pedidos e recebimento", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Button(onClick = { novoPedido = true }) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Novo pedido")
                }
            }
            Text("Registre a quantidade por faixa etária, o custo e o fornecedor. Atualize o status quando o pedido for feito e quando as revistas chegarem. O pedido não lança despesa automaticamente; registre a saída no Fundo EBD quando houver pagamento.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (estado.pedidos.isEmpty()) {
            item { Text("Nenhum pedido registrado neste trimestre.") }
        } else {
            items(estado.pedidos, key = { it.uid ?: "pedido-${it.id}" }) { pedido ->
                CartaoPedidoRevista(
                    pedido = pedido,
                    onStatus = { status -> vm.atualizarPedido(pedido, status) }
                )
            }
        }
    }

    if (novoPedido) {
        NovoPedidoRevistaDialog(
            quantidadeSugerida = (estado.professores.size + estado.elegiveis).coerceAtLeast(1),
            onFechar = { novoPedido = false },
            onSalvar = { faixa, quantidade, valor, fornecedor, observacao ->
                val salvo = vm.salvarPedido(faixa, quantidade, valor, fornecedor, observacao)
                if (salvo) novoPedido = false
                salvo
            }
        )
    }
}

@Composable
private fun IndicadorRevista(titulo: String, valor: String, modifier: Modifier) {
    Column(modifier) {
        Text(valor, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(titulo, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun CartaoRevista(item: AlunoRevistaUi, onEntrega: () -> Unit, professor: Boolean = false) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.aluno.nome, fontWeight = FontWeight.SemiBold)
                    Text(item.classe, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item.entregue) {
                    AssistChip(onClick = {}, label = { Text("Entregue") }, enabled = false)
                }
            }
            if (!professor) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (item.aulasValidas == 0) "Sem aulas válidas registradas"
                    else "${item.presencas}/${item.aulasValidas} presenças • ${item.percentual}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!item.entregue) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onEntrega, modifier = Modifier.fillMaxWidth()) {
                    Text("Registrar entrega gratuita")
                }
            }
            if (!professor && !item.elegivel && !item.entregue) {
                Text("Ainda não atingiu 80%. Pode ser contemplado conforme a disponibilidade do fundo e a meta de expansão aprovada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CartaoPedidoRevista(pedido: PedidoRevista, onStatus: (String) -> Unit) {
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${pedido.faixaEtaria} • ${pedido.quantidade} revistas", fontWeight = FontWeight.SemiBold)
                    Text(pedido.fornecedor.ifBlank { "Fornecedor não informado" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text(when (pedido.status) {
                        PEDIDO_REALIZADO -> "Pedido feito"
                        PEDIDO_RECEBIDO -> "Recebido"
                        else -> "Planejado"
                    }) }
                )
            }
            Text(
                "Unitário: ${dinheiroRevista(pedido.valorUnitarioCentavos)} • Total: ${dinheiroRevista(pedido.valorUnitarioCentavos * pedido.quantidade)}",
                style = MaterialTheme.typography.bodyMedium
            )
            if (pedido.status == PEDIDO_PLANEJADO) {
                OutlinedButton(onClick = { onStatus(PEDIDO_REALIZADO) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Marcar pedido como realizado")
                }
            } else if (pedido.status == PEDIDO_REALIZADO) {
                Button(onClick = { onStatus(PEDIDO_RECEBIDO) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Registrar recebimento")
                }
            } else if (pedido.dataRecebimento != null) {
                Text("Recebido em ${formatarData(pedido.dataRecebimento)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun NovoPedidoRevistaDialog(
    quantidadeSugerida: Int,
    onFechar: () -> Unit,
    onSalvar: (String, String, String, String, String) -> Boolean
) {
    var faixa by remember { mutableStateOf("Adultos") }
    var quantidade by remember { mutableStateOf(quantidadeSugerida.toString()) }
    var valor by remember { mutableStateOf("0,00") }
    var fornecedor by remember { mutableStateOf("") }
    var observacao by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Novo pedido de revistas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(faixa, { faixa = it }, label = { Text("Faixa etária / classe") }, singleLine = true)
                OutlinedTextField(quantidade, { quantidade = it }, label = { Text("Quantidade") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(valor, { valor = it }, label = { Text("Valor unitário (ex.: 15,00)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(fornecedor, { fornecedor = it }, label = { Text("Fornecedor") }, singleLine = true)
                OutlinedTextField(observacao, { observacao = it }, label = { Text("Observação") }, minLines = 2)
                if (erro) Text("Confira a faixa etária, quantidade e valor.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSalvar(faixa, quantidade, valor, fornecedor, observacao).also { erro = !it } }) {
                Text("Salvar")
            }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } }
    )
}
