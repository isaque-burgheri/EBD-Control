package com.ebd.controle.ui

/**
 * Rascunho de pontos: aluno -> (critério -> quantidade). Ausente = não marcado.
 *
 * Mescla três versões do mesmo dia, para a tela recarregar o que mudou no banco (por
 * exemplo, pontos que chegaram de outro celular pela sincronização) SEM apagar o que a
 * pessoa está marcando e SEM transformar o que ela nunca tocou em "pendência":
 *
 *  - [base]: o que o banco tinha quando o rascunho foi iniciado.
 *  - [rascunho]: o que está na tela agora.
 *  - [novoSalvo]: o que o banco tem agora.
 *
 * Para cada (aluno, critério): se o rascunho ainda é igual à base, a pessoa não mexeu e vale o
 * banco; se é diferente, ela mexeu e vale o rascunho — inclusive quando mexeu para DESMARCAR.
 * Sem isto, ponto novo vindo de fora aparecia como "removido pela pessoa" e o salvamento o
 * excluía.
 */
internal fun mesclarRascunho(
    base: Map<Long, Map<Long, Int>>,
    rascunho: Map<Long, Map<Long, Int>>,
    novoSalvo: Map<Long, Map<Long, Int>>
): Map<Long, Map<Long, Int>> {
    val resultado = HashMap<Long, Map<Long, Int>>()
    (base.keys + rascunho.keys + novoSalvo.keys).forEach { alunoId ->
        val b = base[alunoId].orEmpty()
        val r = rascunho[alunoId].orEmpty()
        val n = novoSalvo[alunoId].orEmpty()
        val marcas = HashMap<Long, Int>()
        (b.keys + r.keys + n.keys).forEach { criterioId ->
            val qtdBase = b[criterioId] ?: 0
            val qtdRascunho = r[criterioId] ?: 0
            val qtd = if (qtdRascunho == qtdBase) (n[criterioId] ?: 0) else qtdRascunho
            if (qtd > 0) marcas[criterioId] = qtd
        }
        if (marcas.isNotEmpty()) resultado[alunoId] = marcas
    }
    return resultado
}
