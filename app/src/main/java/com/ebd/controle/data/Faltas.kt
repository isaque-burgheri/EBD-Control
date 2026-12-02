package com.ebd.controle.data

/** Membro que faltou [faltas] chamadas seguidas da própria classe, contando da mais recente. */
data class MembroEmFalta(val alunoId: Long, val nome: String, val classeNome: String, val telefone: String, val faltas: Int)

/** Quantas faltas seguidas acendem o alerta (decisão do coordenador). */
const val FALTAS_PARA_ALERTA = 5

/**
 * Regra do alerta: olha as chamadas da classe do membro da mais nova para a mais antiga e conta
 * as faltas até a primeira presença. Detalhes que importam:
 *  - só vale quem está ativo e não foi excluído;
 *  - chamada em que o membro não tem registro (ele ainda não estava cadastrado) não conta nem
 *    interrompe a contagem;
 *  - chamada excluída não existe para a regra.
 * Quem nunca teve registro de presença não aparece. O resultado vem do maior número de faltas
 * para o menor.
 */
fun membrosComFaltasSeguidas(
    alunos: List<Aluno>, classes: List<Classe>, chamadas: List<Chamada>, presencas: List<Presenca>,
    minimo: Int = FALTAS_PARA_ALERTA
): List<MembroEmFalta> {
    val chamadasDaClasse = chamadas.filter { it.deleted != true }
        .groupBy { it.classeId }
        .mapValues { (_, lista) -> lista.sortedByDescending { it.data } }
    val registro = presencas.filter { it.deleted != true }.associateBy { it.chamadaId to it.alunoId }
    val nomeClasse = classes.associate { it.id to it.nome }

    return alunos.asSequence()
        .filter { it.ativo && it.deleted != true }
        .mapNotNull { a ->
            var faltas = 0
            for (c in chamadasDaClasse[a.classeId].orEmpty()) {
                val p = registro[c.id to a.id] ?: continue
                if (p.presente) break
                faltas++
            }
            if (faltas >= minimo) MembroEmFalta(a.id, a.nome, nomeClasse[a.classeId].orEmpty(), a.telefone, faltas) else null
        }
        .sortedWith(compareByDescending<MembroEmFalta> { it.faltas }.thenBy { it.nome })
        .toList()
}
