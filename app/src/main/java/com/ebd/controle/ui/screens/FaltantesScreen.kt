package com.ebd.controle.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.ebd.controle.data.MembroEmFalta
import com.ebd.controle.data.linkWhatsApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ebd.controle.data.FALTAS_PARA_ALERTA
import com.ebd.controle.ui.DashboardViewModel
import com.ebd.controle.ui.components.abrirWhatsApp

/** Quem está sumido: [FALTAS_PARA_ALERTA] chamadas seguidas sem presença, da maior sequência para a menor. */
@Composable
fun FaltantesScreen() {
    val vm: DashboardViewModel = viewModel()
    val s by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var editando by remember { mutableStateOf<MembroEmFalta?>(null) }

    editando?.let { m ->
        DialogoTelefone(m.nome, m.telefone, onSalvar = { vm.salvarTelefone(m.alunoId, it); editando = null }) {
            editando = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item {
            Text(
                if (s.emFalta.isEmpty()) "Ninguém com $FALTAS_PARA_ALERTA faltas seguidas ou mais."
                else "${s.emFalta.size} ${if (s.emFalta.size == 1) "pessoa" else "pessoas"} com " +
                    "$FALTAS_PARA_ALERTA faltas seguidas ou mais. Toque no ícone de conversa para chamar pelo WhatsApp.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
        items(s.emFalta, key = { it.alunoId }) { m ->
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(m.nome, style = MaterialTheme.typography.titleMedium)
                        Text(
                            m.classeNome,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("${m.faltas} faltas", style = MaterialTheme.typography.labelLarge)
                    if (m.telefone.isBlank()) {
                        TextButton(onClick = { editando = m }) { Text("+ telefone") }
                    } else {
                        IconButton(onClick = {
                            abrirWhatsApp(
                                ctx, m.telefone,
                                "Olá, ${m.nome.substringBefore(' ')}! Aqui é da EBD (Escola Bíblica Dominical). Sentimos a sua falta nos últimos domingos. " +
                                    "Está tudo bem? Estamos orando por você. Um abraço!"
                            )
                        }) { Icon(Icons.AutoMirrored.Filled.Chat, "Chamar ${m.nome} pelo WhatsApp") }
                        TextButton(onClick = { editando = m }) { Text("Editar") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/** Digitar ou corrigir o telefone sem sair da lista. Só aceita número que o WhatsApp consegue abrir. */
@Composable
internal fun DialogoTelefone(nome: String, atual: String, onSalvar: (String) -> Unit, onFechar: () -> Unit) {
    var tel by remember { mutableStateOf(atual) }
    val valido = linkWhatsApp(tel) != null
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Telefone de ${nome.substringBefore(' ')}") },
        text = {
            Column {
                OutlinedTextField(
                    value = tel, onValueChange = { tel = it }, singleLine = true,
                    label = { Text("DDD + número") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = tel.isNotBlank() && !valido
                )
                if (tel.isNotBlank() && !valido) {
                    Text("Use o DDD e o número, ex.: (11) 91234-5678.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSalvar(tel) }, enabled = valido) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } }
    )
}
