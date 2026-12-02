package com.ebd.controle.data

import java.net.URLEncoder

/**
 * Link do WhatsApp (`https://wa.me/...`) para um telefone digitado do jeito que as pessoas digitam:
 * "(11) 91234-5678", "011 91234-5678", "+55 11 91234-5678"... Devolve `null` quando o número não
 * parece um telefone brasileiro (DDD + 8 ou 9 dígitos), em vez de abrir uma conversa com ninguém.
 * O app só ABRE a conversa com o texto sugerido; quem toca em enviar é a pessoa.
 */
fun linkWhatsApp(telefone: String, mensagem: String = ""): String? {
    var d = telefone.filter { it.isDigit() }.trimStart('0')
    if (d.startsWith("55") && d.length >= 12) d = d.drop(2)
    if (d.length != 10 && d.length != 11) return null           // DDD + 8 ou 9 dígitos
    if (d.length == 11 && d[2] != '9') return null               // celular de 9 dígitos começa em 9
    val base = "https://wa.me/55$d"
    return if (mensagem.isBlank()) base else base + "?text=" + URLEncoder.encode(mensagem, "UTF-8").replace("+", "%20")
}
