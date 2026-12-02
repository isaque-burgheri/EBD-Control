package com.ebd.controle.ui.screens

import com.ebd.controle.data.Aluno
import com.ebd.controle.data.Classe
import com.ebd.controle.data.Presenca

/*
 * Regras do rascunho da Chamada, fora da tela para poderem ser testadas.
 *
 * A Chamada acumula tudo em memória e só grava no botão do fim. O rascunho precisa
 * sobreviver à rotação, à troca de aba e à morte do processo — e nada que chegue do banco
 * ou da sincronização pode apagar o que a pessoa já marcou.
 */

/** P, B e R de um aluno na chamada em andamento. */
internal data class Marca(val presente: Boolean, val biblia: Boolean, val revista: Boolean) {
    companion object { val VAZIA = Marca(presente = false, biblia = false, revista = false) }
}

/**
 * Classe a mostrar. Enquanto a lista de classes ainda não chegou (ViewModel recém-criado,
 * Flow começando vazio), MANTÉM a classe atual: zerá-la mudava o contexto e apagava o
 * rascunho toda vez que se voltava para a aba.
 */
internal fun classeEscolhida(atual: Long?, classes: List<Classe>): Long? = when {
    classes.isEmpty() -> atual
    atual != null && classes.any { it.id == atual } -> atual
    else -> classes.first().id
}

/**
 * Junta o que está no banco com o que a pessoa marcou.
 *
 *  - Aluno que a pessoa tocou: vale a marcação dela.
 *  - Os demais: vêm do banco (a presença gravada, ou tudo desmarcado).
 *  - Aluno que saiu da classe: some.
 *  - Lista de alunos ainda vazia (carregando): NADA muda. Tratar "ainda não chegou" como
 *    "ninguém na classe" apagava o rascunho inteiro.
 */
internal fun reconciliarMarcas(
    atuais: Map<Long, Marca>,
    tocados: Collection<Long>,
    alunos: List<Aluno>,
    presencas: List<Presenca>
): Map<Long, Marca> {
    if (alunos.isEmpty()) return atuais
    val doBanco = presencas.associateBy { it.alunoId }
    return alunos.associate { a ->
        a.id to when {
            a.id in tocados -> atuais[a.id] ?: Marca.VAZIA
            else -> doBanco[a.id]?.let { Marca(it.presente, it.biblia, it.revista) } ?: Marca.VAZIA
        }
    }
}

/**
 * Há algo digitado ou marcado que ainda não foi gravado? Lição e oferta só contam se a
 * pessoa mexeu nelas: o valor vindo de uma chamada já gravada não é rascunho.
 */
internal fun temRascunho(
    alunosTocados: Collection<Long>,
    camposEditados: Boolean,
    visitantesPendentes: Int,
    nomeVisitanteDigitado: String,
    telefoneVisitanteDigitado: String
): Boolean = alunosTocados.isNotEmpty() || camposEditados || visitantesPendentes > 0 ||
    nomeVisitanteDigitado.isNotBlank() || telefoneVisitanteDigitado.isNotBlank()
