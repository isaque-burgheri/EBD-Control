package com.ebd.controle.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.HorizontalDivider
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
                    if (m.telefone.isNotBlank()) {
                        IconButton(onClick = {
                            abrirWhatsApp(
                                ctx, m.telefone,
                                "Olá, ${m.nome.substringBefore(' ')}! Sentimos a sua falta na EBD. Está tudo bem? Um abraço!"
                            )
                        }) { Icon(Icons.AutoMirrored.Filled.Chat, "Chamar ${m.nome} pelo WhatsApp") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
