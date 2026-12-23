package com.ebd.controle.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup local completo — todas as tabelas, campo a campo, incluindo a identidade de
 * sincronização (`uid`, `updatedAt`, `deleted`) e os ids originais.
 *
 * Duas decisões que valem explicação:
 *
 * 1. **Os ids são preservados, não remapeados.** A restauração esvazia o banco antes de
 *    gravar, então inserir com o id original é seguro e mantém todos os vínculos
 *    (aluno→classe, presença→chamada, ponto→critério) exatos. A versão anterior remapeava
 *    e descartava em silêncio qualquer registro cujo pai não fosse encontrado.
 *
 * 2. **`uid` e `updatedAt` viajam no arquivo.** Sem eles, a restauração gerava uid novo
 *    para cada linha; com o sync ligado, o app subia a base inteira como se fosse nova, a
 *    planilha duplicava tudo e o pull devolvia as linhas antigas — o banco terminava com
 *    duas cópias completas, e a planilha compartilhada ia junto.
 *
 * Registros com exclusão lógica (`deleted = 1`) também são exportados, de propósito: a
 * exclusão precisa continuar se propagando depois da restauração.
 */

const val VERSAO_BACKUP = 6

/** As tabelas do app, em ordem segura para gravação (pais antes dos filhos). */
data class DadosBackup(
    val classes: List<Classe> = emptyList(),
    val alunos: List<Aluno> = emptyList(),
    val chamadas: List<Chamada> = emptyList(),
    val presencas: List<Presenca> = emptyList(),
    val visitantes: List<Visitante> = emptyList(),
    val revistasAlunos: List<RevistaAluno> = emptyList(),
    val criterios: List<CriterioPontuacao> = emptyList(),
    val pontos: List<PontoLancamento> = emptyList(),
    val contribuicoes: List<ContribuicaoProfessor> = emptyList(),
    val lancamentosFundo: List<LancamentoFundo> = emptyList(),
    val pedidosRevistas: List<PedidoRevista> = emptyList()
) {
    /** Total de registros — mostrado ao usuário depois de restaurar. */
    val total: Int
        get() = classes.size + alunos.size + chamadas.size + presencas.size +
            visitantes.size + revistasAlunos.size + criterios.size + pontos.size +
            contribuicoes.size + lancamentosFundo.size + pedidosRevistas.size
}

/** Lançada quando o arquivo escolhido não é um backup válido. */
class BackupInvalidoException(mensagem: String) : Exception(mensagem)

/* =========================== EXPORTAÇÃO =========================== */

suspend fun exportarBackup(repo: Repository, indentar: Boolean = true): String =
    exportarBackup(repo.coletarParaBackup(), indentar)

/**
 * Monta o arquivo a partir de uma fotografia já tirada do banco. [indentar] = false gera o
 * texto compacto, bem menor — é o que as cópias automáticas usam.
 */
fun exportarBackup(d: DadosBackup, indentar: Boolean = true): String {
    val root = JSONObject()
    root.put("versao", VERSAO_BACKUP)
    root.put("geradoEm", System.currentTimeMillis())
    root.put("esquemaRoom", AppDatabase.VERSAO_ESQUEMA)

    root.put("classes", arr(d.classes) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("nome", it.nome).put("faixaEtaria", it.faixaEtaria)
            .put("professores", it.professores)
    })
    root.put("alunos", arr(d.alunos) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("classeId", it.classeId).put("nome", it.nome)
            .put("dataNascimento", it.dataNascimento ?: JSONObject.NULL)
            .put("telefone", it.telefone).put("cargo", it.cargo)
            .put("ativo", it.ativo).put("especial", it.especial)
            .put("professor", it.professor)
    })
    root.put("chamadas", arr(d.chamadas) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("classeId", it.classeId).put("data", it.data).put("licao", it.licao)
            .put("oferta", it.oferta).put("visitantes", it.visitantes)
    })
    root.put("presencas", arr(d.presencas) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("chamadaId", it.chamadaId).put("alunoId", it.alunoId)
            .put("presente", it.presente).put("biblia", it.biblia).put("revista", it.revista)
    })
    root.put("visitantes", arr(d.visitantes) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("nome", it.nome).put("telefone", it.telefone).put("data", it.data)
            .put("classeId", it.classeId ?: JSONObject.NULL)
            .put("observacao", it.observacao).put("convertido", it.convertido)
    })
    root.put("revistasAlunos", arr(d.revistasAlunos) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("alunoId", it.alunoId).put("ano", it.ano).put("trimestre", it.trimestre)
            .put("temRevista", it.temRevista).put("pago", it.pago)
    })
    root.put("criterios", arr(d.criterios) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("nome", it.nome).put("pontos", it.pontos).put("grupo", it.grupo)
            .put("porQuantidade", it.porQuantidade).put("ordem", it.ordem).put("ativo", it.ativo)
    })
    root.put("pontos", arr(d.pontos) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("alunoId", it.alunoId).put("criterioId", it.criterioId).put("data", it.data)
            .put("pontos", it.pontos).put("quantidade", it.quantidade)
    })
    root.put("lancamentosFundo", arr(d.lancamentosFundo) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("tipo", it.tipo).put("categoria", it.categoria).put("descricao", it.descricao)
            .put("valorCentavos", it.valorCentavos).put("dataCompetencia", it.dataCompetencia)
            .put("dataLancamento", it.dataLancamento).put("forma", it.forma)
            .put("origem", it.origem).put("observacao", it.observacao)
    })
    root.put("pedidosRevistas", arr(d.pedidosRevistas) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("ano", it.ano).put("trimestre", it.trimestre)
            .put("faixaEtaria", it.faixaEtaria).put("quantidade", it.quantidade)
            .put("valorUnitarioCentavos", it.valorUnitarioCentavos)
            .put("fornecedor", it.fornecedor).put("status", it.status)
            .put("dataPedido", it.dataPedido)
            .put("dataRecebimento", it.dataRecebimento ?: JSONObject.NULL)
            .put("observacao", it.observacao)
    })
    root.put("contribuicoes", arr(d.contribuicoes) {
        obj(it.id, it.uid, it.updatedAt, it.deleted)
            .put("alunoId", it.alunoId).put("ano", it.ano).put("mes", it.mes)
            .put("valor", it.valor).put("forma", it.forma).put("data", it.data)
            .put("observacao", it.observacao)
    })

    return if (indentar) root.toString(2) else root.toString()
}

private inline fun <T> arr(lista: List<T>, monta: (T) -> JSONObject) =
    JSONArray().apply { lista.forEach { put(monta(it)) } }

private fun obj(id: Long, uid: String?, updatedAt: Long?, deleted: Boolean?) = JSONObject()
    .put("id", id)
    .put("uid", uid ?: JSONObject.NULL)
    .put("updatedAt", updatedAt ?: JSONObject.NULL)
    .put("deleted", deleted ?: false)

/* =========================== IMPORTAÇÃO =========================== */

/**
 * RESTAURA um backup: apaga tudo e recria a partir do arquivo, dentro de uma
 * transação única. Se qualquer registro falhar, nada é aplicado.
 */
suspend fun importarBackup(repo: Repository, json: String): Int {
    val dados = lerBackup(json)
    repo.restaurarDeBackup(dados)
    return dados.total
}

/**
 * Valida e lê o arquivo SEM tocar no banco. Qualquer problema lança antes de haver
 * algo a desfazer — é também o que confere as cópias automáticas depois de gravadas.
 */
fun lerBackup(json: String, exigirClasses: Boolean = true): DadosBackup {
    val root = try { JSONObject(json) } catch (e: Exception) {
        throw BackupInvalidoException("O arquivo não é um JSON válido.")
    }
    validarBackup(root, exigirClasses)
    return try { lerDados(root) } catch (e: BackupInvalidoException) { throw e } catch (e: Exception) {
        throw BackupInvalidoException("Há um registro incompleto no backup (${e.message}).")
    }
}

/** Tabelas que todo backup, de qualquer versão, tem de trazer. */
private val TABELAS_BASE = listOf("classes", "alunos", "chamadas", "presencas")

/** A partir da versão 4 o arquivo traz as tabelas históricas, mesmo as vazias. */
private val TABELAS_V4 = TABELAS_BASE + listOf(
    "visitantes", "revistasAlunos", "criterios", "pontos", "contribuicoes"
)
private val TABELAS_V5 = TABELAS_V4 + "lancamentosFundo"
private val TABELAS_V6 = TABELAS_V5 + "pedidosRevistas"

/**
 * Confere se o JSON tem cara de backup ANTES de qualquer destruição — a restauração
 * esvazia o banco, então o que dá para checar tem de ser checado aqui.
 *
 * Sem isto, um arquivo `{}` passava direto: o banco era esvaziado, nada era importado
 * e a tela ainda dizia "Backup restaurado".
 */
private fun validarBackup(root: JSONObject, exigirClasses: Boolean) {
    if (!root.has("versao")) {
        throw BackupInvalidoException(
            "Este arquivo não é um backup do EBD Presente (falta o campo \"versao\")."
        )
    }
    val versao = root.optInt("versao", 0)
    if (versao !in 1..VERSAO_BACKUP) {
        throw BackupInvalidoException(
            "Backup na versão $versao; este app entende até a $VERSAO_BACKUP. Atualize o app antes de restaurar."
        )
    }

    // Tabela que falta não é tabela vazia: restaurar apagaria os dados dela sem repor nada.
    for (tabela in when { versao >= 6 -> TABELAS_V6; versao >= 5 -> TABELAS_V5; versao >= 4 -> TABELAS_V4; else -> TABELAS_BASE }) {
        val lista = root.opt(tabela)
        if (lista !is JSONArray) {
            throw BackupInvalidoException(
                "O backup está incompleto: falta a tabela \"$tabela\". Restaurar apagaria esses dados sem repor nada."
            )
        }
        for (i in 0 until lista.length()) {
            if (lista.optJSONObject(i) == null) {
                throw BackupInvalidoException("A tabela \"$tabela\" tem um item inválido (posição ${i + 1}).")
            }
        }
    }

    val classes = root.optJSONArray("classes")
    // Restaurar sem classe apagaria tudo sem repor nada. Já conferir uma CÓPIA recém-gravada
    // não pode exigir isso: um aparelho novo só tem os critérios de fábrica, e a cópia dele
    // precisa existir para a restauração (que apaga isso) poder seguir.
    if (exigirClasses && (classes == null || classes.length() == 0)) {
        throw BackupInvalidoException(
            "O backup não tem nenhuma classe — restaurar apagaria tudo sem repor nada."
        )
    }
    // Um despejo da sincronização usa os mesmos nomes de array, mas identifica a classe
    // por "uid" em vez de "id". Sem esta checagem ele era aceito e todos os alunos
    // acabavam jogados numa única classe.
    val primeira = classes?.optJSONObject(0)
    if (primeira != null && !primeira.has("id") && primeira.has("uid")) {
        throw BackupInvalidoException(
            "Este arquivo é um despejo da sincronização, não um backup. Restaurá-lo embaralharia as classes."
        )
    }
}

private fun lerDados(root: JSONObject) = DadosBackup(
    classes = mapa(root, "classes") {
        Classe(id = id(it), nome = it.getString("nome"),
            faixaEtaria = it.optString("faixaEtaria", ""),
            professores = it.optString("professores", ""),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    },
    alunos = mapa(root, "alunos") {
        Aluno(id = id(it), classeId = it.getLong("classeId"), nome = it.getString("nome"),
            dataNascimento = longOuNulo(it, "dataNascimento"),
            telefone = it.optString("telefone", ""), cargo = it.optString("cargo", ""),
            ativo = it.optBoolean("ativo", true), especial = it.optBoolean("especial", false),
            professor = it.optBoolean("professor", false),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    },
    chamadas = mapa(root, "chamadas") {
        Chamada(id = id(it), classeId = it.getLong("classeId"), data = it.getLong("data"),
            licao = it.optInt("licao", 0), oferta = it.optDouble("oferta", 0.0),
            visitantes = it.optInt("visitantes", 0),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    },
    presencas = mapa(root, "presencas") {
        Presenca(id = id(it), chamadaId = it.getLong("chamadaId"), alunoId = it.getLong("alunoId"),
            presente = it.optBoolean("presente", false), biblia = it.optBoolean("biblia", false),
            revista = it.optBoolean("revista", false),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    },
    visitantes = mapa(root, "visitantes") {
        Visitante(id = id(it), nome = it.getString("nome"), telefone = it.optString("telefone", ""),
            data = it.getLong("data"), classeId = longOuNulo(it, "classeId"),
            observacao = it.optString("observacao", ""), convertido = it.optBoolean("convertido", false),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    },
    revistasAlunos = mapa(root, "revistasAlunos") {
        RevistaAluno(id = id(it), alunoId = it.getLong("alunoId"), ano = it.optInt("ano", 0),
            trimestre = it.optInt("trimestre", 0),
            temRevista = it.optBoolean("temRevista", false), pago = it.optBoolean("pago", false),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    },
    criterios = mapa(root, "criterios") {
        CriterioPontuacao(id = id(it), nome = it.getString("nome"), pontos = it.optInt("pontos", 0),
            grupo = it.optString("grupo", "REGULAR"),
            porQuantidade = it.optBoolean("porQuantidade", false),
            ordem = it.optInt("ordem", 0), ativo = it.optBoolean("ativo", true),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    },
    pontos = mapa(root, "pontos") {
        PontoLancamento(id = id(it), alunoId = it.getLong("alunoId"),
            criterioId = it.getLong("criterioId"), data = it.getLong("data"),
            pontos = it.optInt("pontos", 0), quantidade = it.optInt("quantidade", 1).coerceAtLeast(1),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    },
    lancamentosFundo = mapa(root, "lancamentosFundo") {
        LancamentoFundo(
            id = id(it), tipo = it.getString("tipo"), categoria = it.getString("categoria"),
            descricao = it.getString("descricao"), valorCentavos = it.getLong("valorCentavos"),
            dataCompetencia = it.getLong("dataCompetencia"), dataLancamento = it.getLong("dataLancamento"),
            forma = it.optString("forma", FUNDO_DINHEIRO), origem = it.optString("origem", ""),
            observacao = it.optString("observacao", ""),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it)
        )
    },
    pedidosRevistas = mapa(root, "pedidosRevistas") {
        PedidoRevista(
            id = id(it), ano = it.getInt("ano"), trimestre = it.getInt("trimestre"),
            faixaEtaria = it.getString("faixaEtaria"), quantidade = it.getInt("quantidade"),
            valorUnitarioCentavos = it.getLong("valorUnitarioCentavos"),
            fornecedor = it.optString("fornecedor", ""), status = it.optString("status", PEDIDO_PLANEJADO),
            dataPedido = it.optLong("dataPedido"), dataRecebimento = it.optLong("dataRecebimento").takeIf { d -> d > 0L },
            observacao = it.optString("observacao", ""), uid = uid(it),
            updatedAt = updatedAt(it), deleted = deleted(it)
        )
    },
    contribuicoes = mapa(root, "contribuicoes") {
        ContribuicaoProfessor(id = id(it), alunoId = it.getLong("alunoId"),
            ano = it.optInt("ano", 0), mes = it.optInt("mes", 0),
            valor = it.optDouble("valor", 0.0),
            forma = it.optString("forma", FORMA_DINHEIRO).ifBlank { FORMA_DINHEIRO },
            data = it.optLong("data", 0L), observacao = it.optString("observacao", ""),
            uid = uid(it), updatedAt = updatedAt(it), deleted = deleted(it))
    }
)

private inline fun <T> mapa(root: JSONObject, chave: String, monta: (JSONObject) -> T): List<T> {
    val lista = root.optJSONArray(chave) ?: return emptyList()
    return (0 until lista.length()).mapNotNull { lista.optJSONObject(it) }.map { monta(it) }
}

// id 0 faz o Room gerar um novo; preservamos o original sempre que o arquivo o traz.
private fun id(o: JSONObject) = o.optLong("id", 0L)
private fun uid(o: JSONObject) = if (o.isNull("uid")) null else o.optString("uid").ifBlank { null }
private fun updatedAt(o: JSONObject) = longOuNulo(o, "updatedAt")
private fun deleted(o: JSONObject) = o.optBoolean("deleted", false)
private fun longOuNulo(o: JSONObject, k: String): Long? =
    if (!o.has(k) || o.isNull(k)) null else o.optLong(k)
