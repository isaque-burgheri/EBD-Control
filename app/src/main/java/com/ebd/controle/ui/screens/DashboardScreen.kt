package com.ebd.controle.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.ebd.controle.data.formatarData
import com.ebd.controle.data.formatarMoeda
import com.ebd.controle.ui.DashboardViewModel
import com.ebd.controle.ui.components.Kicker
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.automirrored.filled.Chat
import com.ebd.controle.data.FALTAS_PARA_ALERTA
import com.ebd.controle.data.hojeMillis
import com.ebd.controle.ui.nav.navegar
import com.ebd.controle.ui.theme.LocalAppBrushes
import com.ebd.controle.ui.theme.Realce
import com.ebd.controle.ui.theme.RealceConteudo
import java.util.Calendar

@Composable
fun DashboardScreen(nav: NavController) {
    val vm: DashboardViewModel = viewModel()
    val s by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        // ----- O que se faz no domingo vem primeiro -----
        item { DestaqueChamada(s.ultimaData) { navegar(nav, "chamada") } }

        // ----- Números, como numa página de relatório: sem caixas -----
        item {
            Column {
                Row(Modifier.padding(vertical = 8.dp)) {
                    Numero(s.totalClasses.toString(), "Classes", Modifier.weight(1f))
                    Numero(s.totalAlunos.toString(), "Membros", Modifier.weight(1f))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Numero(formatarMoeda(s.ofertasMes), "Ofertas do mês", Modifier.padding(vertical = 12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // ----- Visitantes: só chama atenção quando há alguém esperando -----
        item {
            val pendentes = s.visitantesPendentes
            LinhaAcao(
                titulo = "Visitantes",
                detalhe = if (pendentes == 0) "Nenhum contato pendente"
                          else "$pendentes aguardando acompanhamento",
                icone = Icons.Filled.PersonAdd,
                destaque = pendentes > 0
            ) { navegar(nav, "visitantes") }
        }

        // ----- Faltas seguidas: só aparece quando há alguém para procurar -----
        if (s.emFalta.isNotEmpty()) {
            item { SecaoTitulo("Para procurar", "$FALTAS_PARA_ALERTA faltas seguidas ou mais") }
            items(s.emFalta, key = { it.alunoId }) { m ->
                Column {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.nome, style = MaterialTheme.typography.titleMedium)
                            Text(m.classeNome, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${m.faltas} faltas", style = MaterialTheme.typography.labelLarge)
                        if (m.telefone.isNotBlank()) {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            IconButton(onClick = {
                                com.ebd.controle.ui.components.abrirWhatsApp(
                                    ctx, m.telefone, "Olá, ${m.nome.substringBefore(' ')}! Sentimos a sua falta na EBD. Está tudo bem? Um abraço!"
                                )
                            }) { Icon(Icons.AutoMirrored.Filled.Chat, "Chamar ${m.nome} pelo WhatsApp") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // ----- Aniversariantes -----
        item { SecaoTitulo("Aniversariantes", "próximos 30 dias") }
        if (s.aniversariantes.isEmpty()) {
            item {
                TextoVazio("Nenhum aniversário próximo. Cadastre a data de nascimento em Membros.")
            }
        } else {
            items(s.aniversariantes.take(5)) { a ->
                Column {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.nome, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${a.classe} • ${a.diaSemana}, ${formatarData(a.dataNascimento)} • fará ${a.idadeQueFara}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(a.quando, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // ----- Atalhos em duas colunas -----
        item { SecaoTitulo("Mais") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    Triple("Relatórios", Icons.Filled.Assessment, "relatorios"),
                    Triple("Contribuições", Icons.Filled.VolunteerActivism, "contribuicoes"),
                    Triple("Classes", Icons.Filled.School, "classes"),
                    Triple("Aniversários", Icons.Filled.Cake, "aniversarios"),
                    Triple("Backup", Icons.Filled.CloudSync, "backup")
                ).chunked(2).forEach { par ->
                    Row(Modifier.height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        par.forEach { (titulo, icone, rota) ->
                            Atalho(titulo, icone, Modifier.weight(1f).fillMaxHeight()) { nav.navigate(rota) }
                        }
                        if (par.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Bloco preto quente com o limão: a única peça "alta" da tela. */
@Composable
private fun DestaqueChamada(ultimaData: Long?, onClick: () -> Unit) {
    val escuro = LocalAppBrushes.current.escuro
    val fundo = if (escuro) MaterialTheme.colorScheme.surfaceContainerHigh else RealceConteudo
    val texto = Color(0xFFF6F2EA)
    Surface(color = fundo, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp)) {
            Kicker(saudacao() + " • " + formatarData(hojeMillis()), cor = Realce)
            Spacer(Modifier.height(12.dp))
            Text(
                text = buildAnnotatedString {
                    append("Escola ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Realce)) { append("Bíblica") }
                    append("\nDominical")
                },
                style = MaterialTheme.typography.displaySmall,
                color = texto
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (ultimaData == null) "Nenhuma chamada registrada ainda."
                else "Última chamada em ${formatarData(ultimaData)}",
                style = MaterialTheme.typography.bodyMedium,
                color = texto.copy(alpha = 0.78f)
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = Realce, contentColor = RealceConteudo),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.HowToReg, null)
                Spacer(Modifier.width(8.dp))
                Text("Fazer chamada")
            }
        }
    }
}

@Composable
private fun Numero(valor: String, rotulo: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(valor, style = MaterialTheme.typography.displaySmall)
        Kicker(rotulo)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinhaAcao(titulo: String, detalhe: String, icone: ImageVector, destaque: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (destaque) Realce else MaterialTheme.colorScheme.surface,
        contentColor = if (destaque) RealceConteudo else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icone, null)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(detalhe, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Filled.ChevronRight, null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Atalho(titulo: String, icone: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(16.dp)) {
            Icon(icone, null)
            Spacer(Modifier.height(16.dp))
            Text(titulo, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SecaoTitulo(titulo: String, sufixo: String = "") {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 8.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        if (sufixo.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                sufixo,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
    }
}

@Composable
private fun TextoVazio(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun saudacao(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        h < 12 -> "Bom dia"
        h < 18 -> "Boa tarde"
        else -> "Boa noite"
    }
}
