package com.ebd.controle.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.ebd.controle.BuildConfig
import com.ebd.controle.data.SyncStatus
import com.ebd.controle.data.formatarData
import com.ebd.controle.ui.SettingsViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(nav: NavController) {
    // Usamos o ComponentActivity como dono do ViewModel para ser o MESMO do MainActivity
    val activity = LocalContext.current as ComponentActivity
    val settingsVm: SettingsViewModel = viewModel(activity)
    val isDark by settingsVm.isDarkMode.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Configurações",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // Seção Aparência
        SettingsSection(title = "Aparência", icon = Icons.Filled.Palette) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Tema Escuro", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Alternar entre cores claras e escuras",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isDark,
                    onCheckedChange = { settingsVm.setDarkMode(it) },
                    colors = com.ebd.controle.ui.components.realceSwitchColors()
                )
            }
        }

        // Lembrete de domingo
        SettingsSection(title = "Lembrete", icon = Icons.Filled.Notifications) {
            val lembrete by settingsVm.lembrete.collectAsStateWithLifecycle()
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Lembrar da chamada no domingo", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Um aviso às 10h20, só se alguma classe ainda não fez a chamada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = lembrete,
                    onCheckedChange = { settingsVm.setLembrete(it) },
                    colors = com.ebd.controle.ui.components.realceSwitchColors()
                )
            }
        }

        // Seção Dados
        SettingsSection(title = "Nuvem e Backup", icon = Icons.Filled.Storage) {
            val syncUrl by settingsVm.syncUrl.collectAsStateWithLifecycle()
            val autoSync by settingsVm.autoSync.collectAsStateWithLifecycle()
            val syncStatus by settingsVm.syncStatus.collectAsStateWithLifecycle()
            val ultimaSync by settingsVm.ultimaSync.collectAsStateWithLifecycle()
            val sincronizando = syncStatus == SyncStatus.SINCRONIZANDO
            val scope = rememberCoroutineScope()
            val snackbar = remember { SnackbarHostState() }

            // O texto vive local e só é persistido ao sair do campo: ligado direto ao
            // ViewModel, colar uma URL de ~90 caracteres enfileirava ~90 gravações em
            // disco, uma por tecla.
            var urlEditada by remember(syncUrl) { mutableStateOf(syncUrl) }
            // A URL é um segredo: só aparece inteira enquanto se edita (ombro alheio, captura de tela).
            var urlEmEdicao by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = urlEditada,
                visualTransformation = if (urlEmEdicao) VisualTransformation.None else MascaraDaUrl,
                onValueChange = { urlEditada = it },
                label = { Text("URL do Google Apps Script") },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { foco ->
                        urlEmEdicao = foco.isFocused
                        if (!foco.isFocused && urlEditada.trim() != syncUrl) {
                            settingsVm.setSyncUrl(urlEditada)
                        }
                    },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { settingsVm.setSyncUrl(urlEditada) }),
                placeholder = { Text("https://script.google.com/macros/s/...") }
            )

            Spacer(Modifier.height(8.dp))

            // Liga/desliga a sincronização automática (padrão: ligada)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Sincronização automática", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Atualiza sozinho ao abrir, a cada 15 min e após cada alteração.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoSync,
                    onCheckedChange = { settingsVm.setAutoSync(it) },
                    colors = com.ebd.controle.ui.components.realceSwitchColors()
                )
            }

            // Estado da última sincronização
            Text(
                text = when (syncStatus) {
                    SyncStatus.SINCRONIZANDO -> "Sincronizando..."
                    SyncStatus.ERRO -> "Última tentativa falhou — toque em \"Sincronizar agora\"."
                    else -> "Última sincronização: " + tempoRelativoSync(ultimaSync)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (syncStatus == SyncStatus.ERRO) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Sincronização manual sob demanda (a automática já cuida do resto)
            Button(
                onClick = {
                    settingsVm.setSyncUrl(urlEditada)
                    settingsVm.sincronizar { _, msg ->
                        scope.launch { snackbar.showSnackbar(msg) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !sincronizando && urlEditada.isNotBlank(),
                shape = RoundedCornerShape(8.dp)
            ) {
                if (sincronizando) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Sincronizando...")
                } else {
                    Text("Sincronizar agora")
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp), thickness = 0.5.dp)

            SettingsItem(
                title = "Gerenciar Backup Local",
                subtitle = "Exportar ou restaurar arquivo .json",
                onClick = { nav.navigate("backup") }
            )
            
            SnackbarHost(hostState = snackbar)
        }

        // Seção Zona de perigo (resetar app)
        SecaoZonaDePerigo(settingsVm)

        Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                // Lido do build, não escrito à mão: o texto fixo aqui dizia 1.1.0
                // enquanto o Gradle já ia na 3.0. O número entre parênteses é o
                // versionCode — é ele que identifica o APK instalado em cada celular.
                "Isaque S. Burgheri • Versão ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Texto curto e amigável para "quando foi a última sincronização". */
private fun tempoRelativoSync(millis: Long): String {
    if (millis <= 0L) return "nunca"
    val diff = System.currentTimeMillis() - millis
    val min = diff / 60000L
    return when {
        min < 1L -> "agora mesmo"
        min < 60L -> "há $min min"
        min < 1440L -> "há ${min / 60L} h"
        else -> formatarData(millis)
    }
}

@Composable
private fun SecaoZonaDePerigo(settingsVm: SettingsViewModel) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var etapa by remember { mutableStateOf(0) } // 0=nada, 1=primeira confirmação, 2=confirmação final

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Zona de perigo",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(12.dp))

            Text(
                "Apaga todos os dados deste celular (classes, membros, chamadas, " +
                    "finanças e visitantes) e começa do zero. A URL da planilha e o " +
                    "tema escolhido são mantidos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = { etapa = 1 },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Filled.DeleteForever, null)
                Spacer(Modifier.width(8.dp))
                Text("Resetar o app (apagar tudo)")
            }

            SnackbarHost(hostState = snackbar)
        }
    }

    // 1ª confirmação
    if (etapa == 1) {
        AlertDialog(
            onDismissRequest = { etapa = 0 },
            icon = { Icon(Icons.Filled.WarningAmber, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Apagar todos os dados?") },
            text = {
                Text(
                    "Isto vai apagar TODOS os dados deste celular e não tem como desfazer.\n\n" +
                        "Se quiser guardar uma cópia antes, cancele e use Backup → Exportar, " +
                        "ou use as cópias automáticas em Backup e dados."
                )
            },
            confirmButton = {
                TextButton(onClick = { etapa = 2 }) {
                    Text("Continuar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { etapa = 0 }) { Text("Cancelar") } }
        )
    }

    // 2ª confirmação (final)
    if (etapa == 2) {
        AlertDialog(
            onDismissRequest = { etapa = 0 },
            icon = { Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Tem certeza absoluta?") },
            text = { Text("Última confirmação. Os dados serão apagados imediatamente.") },
            confirmButton = {
                TextButton(onClick = {
                    etapa = 0
                    settingsVm.resetarApp { _, msg ->
                        scope.launch { snackbar.showSnackbar(msg) }
                    }
                }) {
                    Text("Apagar tudo agora", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { etapa = 0 }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun SettingsSection(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun SettingsItem(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Troca o miolo da URL do script por pontos, sem mudar o tamanho do texto. */
private val MascaraDaUrl = VisualTransformation { texto ->
    val t = texto.text
    val ini = t.indexOf("/s/").let { if (it < 0) -1 else it + 3 }
    val fim = t.indexOf("/exec")
    val mascarado = if (ini in 0 until fim) t.substring(0, ini) + "•".repeat(fim - ini) + t.substring(fim) else t
    TransformedText(AnnotatedString(mascarado), OffsetMapping.Identity)
}
