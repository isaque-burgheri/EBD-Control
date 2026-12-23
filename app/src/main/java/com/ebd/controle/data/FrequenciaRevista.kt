package com.ebd.controle.data

/**
 * Elegibilidade inicial do Revista Presente.
 * Cada ausência permanece no denominador; não há regra de justificativa.
 * Professores são sempre contemplados, independentemente da frequência.
 */
fun elegivelRevistaPresente(
    presencas: Int,
    aulasValidas: Int,
    professor: Boolean = false,
    percentualMinimo: Int = 80
): Boolean {
    if (professor) return true
    if (aulasValidas <= 0 || presencas < 0 || presencas > aulasValidas) return false
    val minimo = (aulasValidas * percentualMinimo + 99) / 100
    return presencas >= minimo
}
