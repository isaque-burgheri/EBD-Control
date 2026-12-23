package com.ebd.controle.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ebd.controle.ui.AlunoRevistaUi
import com.ebd.controle.ui.RevistaPresenteViewModel

@Composable
fun RevistaPresenteScreen() {
    val vm: RevistaPresenteViewModel = viewModel()
    val estado by vm.estado.collectAsStateWithLifecycle()
    val periodo by vm.periodoAtual.collectAsStateWithLifecycle()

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
            if (!item.entregue && (professor || item.elegivel)) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onEntrega, modifier = Modifier.fillMaxWidth()) {
                    Text("Registrar entrega gratuita")
                }
            } else if (!professor && !item.elegivel && !item.entregue) {
                Text("Ainda não atingiu o critério. A revista continua acessível; a frequência define a prioridade da distribuição gratuita nesta etapa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
