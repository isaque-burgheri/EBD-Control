package com.ebd.controle.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Cópias de segurança feitas pelo próprio app, sem ninguém precisar lembrar.
 *
 *  - DIARIO: uma por dia, na primeira vez que o app abre. Guarda as últimas 14.
 *  - SEGURANCA: feita imediatamente ANTES de restaurar um backup ou resetar o app,
 *    que são as duas ações que apagam tudo. Guarda as últimas 15, separadas das
 *    diárias para que uma não expulse a outra.
 *
 * As cópias ficam no armazenamento interno do app, que some se o app for desinstalado.
 * Por isso há também uma pasta opcional, escolhida uma vez, para onde cada cópia é
 * espelhada (Drive, cartão, Downloads...).
 *
 * Toda cópia é relida e conferida depois de gravada; uma cópia que não abre de volta
 * não conta como cópia.
 */
class BackupAutomatico(private val ctx: Context, private val repo: Repository) {

    enum class Tipo(val prefixo: String, val manter: Int) {
        DIARIO("diario", 14),
        SEGURANCA("antes-de", 15)
    }

    data class Copia(val arquivo: File, val tipo: Tipo, val quando: Long)

    private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    internal val pasta: File get() = File(ctx.filesDir, "backups")

    /** Cópias guardadas no aparelho, da mais nova para a mais velha. */
    fun listar(): List<Copia> =
        pasta.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
            .mapNotNull { f ->
                val tipo = Tipo.entries.firstOrNull { f.name.startsWith("ebd-${it.prefixo}-") } ?: return@mapNotNull null
                Copia(f, tipo, f.lastModified())
            }
            .sortedByDescending { it.quando }

    /**
     * Grava uma cópia. Devolve o arquivo, ou `null` se não há nada a proteger (banco
     * vazio). Lança exceção se não conseguir gravar ou se a cópia não abrir de volta:
     * quem chama antes de apagar dados deve ABORTAR nesse caso.
     */
    suspend fun criar(tipo: Tipo, motivo: String = ""): File? {
        // Uma única leitura do banco: o texto e a conferência saem da mesma fotografia, então
        // uma edição no meio não faz a cópia "não conferir". Texto compacto, sem indentação.
        val dados = repo.coletarParaBackup()
        if (dados.total == 0) return null

        val json = exportarBackup(dados, indentar = false)
        check(pasta.isDirectory || pasta.mkdirs()) { "não foi possível criar a pasta de cópias" }

        val sufixo = motivo.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val nome = "ebd-${tipo.prefixo}-${FORMATO.format(LocalDateTime.now())}" +
            (if (sufixo.isEmpty()) "" else "-$sufixo") + ".json"
        val temporario = File(pasta, "$nome.tmp")
        val destino = File(pasta, nome)
        try {
            temporario.writeText(json)
            // Releitura: o mesmo caminho da restauração, sem tocar no banco.
            val lido = lerBackup(temporario.readText(), exigirClasses = false)
            check(lido.total == dados.total) { "a cópia gravada não confere com o banco" }
            check(temporario.renameTo(destino)) { "não foi possível concluir a cópia" }
        } finally {
            temporario.delete()
        }

        rodar(tipo)
        if (pastaEspelho == null) prefs.edit().putString(PREF_ULTIMO_ERRO, "").apply()
        espelhar(destino)
        return destino
    }

    /** Cópia diária, se ainda não houve uma nas últimas 20 horas. Falha em silêncio. */
    suspend fun diarioSeNecessario(): File? {
        val ultima = listar().firstOrNull { it.tipo == Tipo.DIARIO }?.quando ?: 0L
        if (System.currentTimeMillis() - ultima < VINTE_HORAS) return null
        return try {
            criar(Tipo.DIARIO)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Throwable, e não Exception: falta de memória também não pode derrubar o app
            // toda vez que ele abre.
            prefs.edit().putString(PREF_ULTIMO_ERRO, "Cópia diária falhou: ${e.message ?: e.javaClass.simpleName}").apply()
            null
        }
    }

    /** Mantém só as mais novas de cada tipo. */
    private fun rodar(tipo: Tipo) {
        listar().filter { it.tipo == tipo }.drop(tipo.manter).forEach { it.arquivo.delete() }
    }

    /* ----------------------- pasta espelho (opcional) ----------------------- */

    val pastaEspelho: String? get() = prefs.getString(PREF_PASTA, null)
    val ultimoEspelho: String get() = prefs.getString(PREF_ULTIMO_ESPELHO, "") ?: ""
    val ultimoErro: String get() = prefs.getString(PREF_ULTIMO_ERRO, "") ?: ""

    fun definirPastaEspelho(arvore: Uri?) {
        prefs.edit().putString(PREF_PASTA, arvore?.toString()).apply()
    }

    /**
     * Copia o arquivo para a pasta escolhida e apaga as mais velhas de lá. Nunca lança:
     * o resultado fica em [ultimoEspelho] / [ultimoErro] para a tela mostrar.
     */
    private fun espelhar(arquivo: File) {
        val arvore = pastaEspelho?.let { Uri.parse(it) } ?: return
        try {
            val resolver = ctx.contentResolver
            val raiz = DocumentsContract.buildDocumentUriUsingTree(arvore, DocumentsContract.getTreeDocumentId(arvore))
            val novo = DocumentsContract.createDocument(resolver, raiz, "application/json", arquivo.name)
                ?: error("a pasta escolhida não aceitou o arquivo")
            resolver.openOutputStream(novo)?.use { it.write(arquivo.readBytes()) }
                ?: error("não foi possível gravar na pasta escolhida")

            // Rodízio dentro da pasta: só arquivos com o nosso nome.
            val filhos = DocumentsContract.buildChildDocumentsUriUsingTree(arvore, DocumentsContract.getTreeDocumentId(arvore))
            val existentes = mutableListOf<Pair<String, String>>() // id, nome
            resolver.query(filhos, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) existentes += c.getString(0) to (c.getString(1) ?: "")
            }
            Tipo.entries.forEach { t ->
                existentes.filter { it.second.startsWith("ebd-${t.prefixo}-") }
                    .sortedByDescending { it.second }.drop(t.manter).forEach {
                        DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(arvore, it.first))
                    }
            }
            prefs.edit().putString(PREF_ULTIMO_ESPELHO, FORMATO.format(LocalDateTime.now()))
                .putString(PREF_ULTIMO_ERRO, "").apply()
        } catch (e: Exception) {
            prefs.edit().putString(PREF_ULTIMO_ERRO, "Pasta de cópias: ${e.message}").apply()
        }
    }

    companion object {
        private val FORMATO = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
        private const val VINTE_HORAS = 20L * 60 * 60 * 1000
        private const val PREF_PASTA = "backup_pasta"
        private const val PREF_ULTIMO_ESPELHO = "backup_ultimo_espelho"
        private const val PREF_ULTIMO_ERRO = "backup_ultimo_erro"

        /** Texto de uma cópia para a tela: "01/12/2026 08:15". */
        fun rotulo(c: Copia): String =
            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(c.quando), ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
    }
}
