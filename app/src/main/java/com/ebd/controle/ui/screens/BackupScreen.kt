package com.ebd.controle.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ebd.controle.EBDApp
import com.ebd.controle.data.BackupAutomatico
import com.ebd.controle.data.exportarBackup
import com.ebd.controle.data.importarBackup
import com.ebd.controle.data.lerBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupScreen() {
    val ctx = LocalContext.current
    val app = remember { ctx.applicationContext as EBDApp }
    val repo = app.repository
    val auto = app.backupAutomatico
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    // Arquivo escolhido ou cópia automática que o usuário quer restaurar, aguardando confirmação.
    var restaurarCopia by remember { mutableStateOf<BackupAutomatico.Copia?>(null) }
    var confirmarArquivo by remember { mutableStateOf(false) }
    var copiaParaSalvar by remember { mutableStateOf<BackupAutomatico.Copia?>(null) }
    var copias by remember { mutableStateOf(auto.listar()) }
    var pastaEspelho by remember { mutableStateOf(auto.pastaEspelho) }

    /**
     * Restaura com a sincronização parada e, ANTES de apagar, guarda uma cópia do que há
     * hoje. O arquivo é validado primeiro; se a cópia de segurança falhar, nada é apagado.
     */
    suspend fun restaurar(json: String) {
        try {
            val total = withContext(Dispatchers.IO) {
                lerBackup(json) // recusa arquivo inválido sem tocar em nada
                app.syncManager.semSincronizar {
                    auto.criar(BackupAutomatico.Tipo.SEGURANCA, "restauracao")
                    importarBackup(repo, json)
                }
            }
            copias = auto.listar()
            snackbar.showSnackbar(
                "Backup restaurado — $total registros. O que havia antes ficou numa cópia de segurança. " +
                    "Com a sincronização ligada, a planilha pode desfazer parte da restauração."
            )
        } catch (e: Exception) {
            snackbar.showSnackbar("Nada foi alterado. Erro ao restaurar: ${e.message}")
        }
    }

    val exportar = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val json = withContext(Dispatchers.IO) { exportarBackup(repo) }
                withContext(Dispatchers.IO) {
                    // Um stream nulo antes gerava arquivo vazio com mensagem de sucesso:
                    // o pior desfecho possível, porque o usuário guarda o nada achando
                    // que está protegido.
                    val saida = ctx.contentResolver.openOutputStream(uri)
                        ?: error("não foi possível gravar no local escolhido")
                    saida.use { it.write(json.toByteArray()) }
                }
                snackbar.showSnackbar("Backup exportado com sucesso.")
            } catch (e: Exception) {
                snackbar.showSnackbar("Erro ao exportar: ${e.message}")
            }
        }
    }

    val importar = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            val json = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            }
            if (json == null) snackbar.showSnackbar("Não foi possível ler o arquivo escolhido.")
            else restaurar(json)
        }
    }

    val salvarCopia = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val copia = copiaParaSalvar
        copiaParaSalvar = null
        if (uri != null && copia != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val saida = ctx.contentResolver.openOutputStream(uri)
                        ?: error("não foi possível gravar no local escolhido")
                    saida.use { it.write(copia.arquivo.readBytes()) }
                }
                snackbar.showSnackbar("Cópia salva.")
            } catch (e: Exception) {
                snackbar.showSnackbar("Erro ao salvar a cópia: ${e.message}")
            }
        }
    }

    val escolherPasta = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val permitido = runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.isSuccess
            if (!permitido) {
                scope.launch { snackbar.showSnackbar("O Android não permitiu guardar o acesso a essa pasta. Escolha outra.") }
                return@rememberLauncherForActivityResult
            }
            auto.definirPastaEspelho(uri)
            pastaEspelho = auto.pastaEspelho
            // Primeira cópia já agora, para a pessoa ver que funcionou.
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { auto.criar(BackupAutomatico.Tipo.DIARIO) } }
                copias = auto.listar()
                snackbar.showSnackbar(
                    if (auto.ultimoErro.isBlank()) "Pasta definida. Cópia enviada." else auto.ultimoErro
                )
            }
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { p ->
        Column(
            Modifier.fillMaxSize().padding(p).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Como funcionam os dados", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tudo fica salvo no próprio celular (funciona sem internet). " +
                        "O backup gera um arquivo com TODOS os dados: classes, membros, chamadas, " +
                        "presenças, visitantes, revistas, pontuação e contribuições. " +
                        "O arquivo tem telefones e datas de nascimento: guarde em lugar privado e " +
                        "não envie em grupos.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Button(onClick = { exportar.launch("ebd-backup.json") }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Download, null); Spacer(Modifier.width(8.dp)); Text("Exportar backup (.json)")
            }
            OutlinedButton(onClick = { confirmarArquivo = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Restore, null); Spacer(Modifier.width(8.dp)); Text("Restaurar backup (.json)")
            }

            Text(
                "A restauração SUBSTITUI todos os dados atuais pelos do arquivo. O app guarda antes " +
                    "uma cópia do que havia, e recusa arquivos incompletos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(Modifier.padding(vertical = 4.dp))

            Text("Cópias automáticas", style = MaterialTheme.typography.titleLarge)
            Text(
                "Uma por dia, ao abrir o app, mais uma antes de restaurar ou resetar. Ficam só neste " +
                    "celular e somem se o app for desinstalado: escolha uma pasta para guardar também fora dele.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { escolherPasta.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (pastaEspelho == null) "Escolher pasta para cópias" else "Trocar a pasta de cópias")
            }
            if (pastaEspelho != null) {
                Text(
                    if (auto.ultimoEspelho.isNotBlank()) "Última cópia na pasta: ${auto.ultimoEspelho}"
                    else "Pasta definida. Aguardando a primeira cópia.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (auto.ultimoErro.isNotBlank()) {
                Text(auto.ultimoErro, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            if (copias.isEmpty()) {
                Text("Nenhuma cópia ainda.", style = MaterialTheme.typography.bodyMedium)
            }
            copias.forEach { copia ->
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            BackupAutomatico.rotulo(copia) + if (copia.tipo == BackupAutomatico.Tipo.DIARIO) " • diária"
                            else " • antes de restaurar ou resetar",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("${copia.arquivo.length() / 1024} KB", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { restaurarCopia = copia }) { Text("Restaurar") }
                            TextButton(onClick = {
                                copiaParaSalvar = copia
                                salvarCopia.launch(copia.arquivo.name)
                            }) { Text("Salvar em outro lugar") }
                        }
                    }
                }
            }
        }
    }

    if (confirmarArquivo) {
        AlertDialog(
            onDismissRequest = { confirmarArquivo = false },
            title = { Text("Restaurar backup?") },
            text = {
                Text("Isto vai APAGAR todos os dados que estão hoje no aparelho e colocar no lugar " +
                    "os dados do arquivo escolhido. Antes, o app guarda uma cópia do que há hoje. Deseja continuar?")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarArquivo = false
                    importar.launch(arrayOf("application/json"))
                }) { Text("Sim, escolher o arquivo") }
            },
            dismissButton = { TextButton(onClick = { confirmarArquivo = false }) { Text("Cancelar") } }
        )
    }

    restaurarCopia?.let { copia ->
        AlertDialog(
            onDismissRequest = { restaurarCopia = null },
            title = { Text("Restaurar a cópia de ${BackupAutomatico.rotulo(copia)}?") },
            text = {
                Text("Os dados de hoje serão substituídos pelos desta cópia. Antes, o app guarda uma " +
                    "cópia do que há hoje.")
            },
            confirmButton = {
                TextButton(onClick = {
                    restaurarCopia = null
                    scope.launch {
                        val json = withContext(Dispatchers.IO) { runCatching { copia.arquivo.readText() }.getOrNull() }
                        if (json == null) snackbar.showSnackbar("Não foi possível ler a cópia.") else restaurar(json)
                    }
                }) { Text("Sim, restaurar") }
            },
            dismissButton = { TextButton(onClick = { restaurarCopia = null }) { Text("Cancelar") } }
        )
    }
}
