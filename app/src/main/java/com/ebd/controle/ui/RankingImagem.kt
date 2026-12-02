package com.ebd.controle.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File

/** Uma linha da imagem: posição, nome (ou "Participante") e pontos. */
data class LinhaDaImagem(val posicao: Int, val nome: String, val pontos: Int)

/** Quantas posições cabem numa imagem legível para o grupo. */
const val LIMITE_DA_IMAGEM = 15

/**
 * Prepara as linhas da imagem a partir do ranking já ordenado. Com [ocultarNomes], ninguém é
 * identificado: fica só a posição e os pontos, para divulgar sem expor os membros. Só entram
 * quem tem ponto: a lista de quem tem zero não diz nada para o grupo.
 */
fun linhasDaImagem(ranking: List<Pair<String, Int>>, ocultarNomes: Boolean): List<LinhaDaImagem> =
    ranking.filter { it.second > 0 }
        .take(LIMITE_DA_IMAGEM)
        .mapIndexed { i, (nome, pontos) -> LinhaDaImagem(i + 1, if (ocultarNomes) "Participante" else nome, pontos) }

private const val LARGURA = 1080
private const val ALTURA_LINHA = 104
private const val ALTURA_TOPO = 250
private const val ALTURA_RODAPE = 96

/** Desenha o ranking na identidade do app: fundo preto quente, limão no primeiro lugar, papel no texto. */
fun desenharRanking(titulo: String, subtitulo: String, linhas: List<LinhaDaImagem>): Bitmap {
    val altura = ALTURA_TOPO + maxOf(linhas.size, 1) * ALTURA_LINHA + ALTURA_RODAPE
    val bmp = Bitmap.createBitmap(LARGURA, altura, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val preto = 0xFF1A1615.toInt(); val limao = 0xFFDBFFA5.toInt()
    val papel = 0xFFF1ECE2.toInt(); val areia = 0xFFA8A194.toInt(); val linha = 0xFF3D3633.toInt()
    c.drawColor(preto)

    fun tinta(cor: Int, tam: Float, negrito: Boolean = false, serifa: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cor; textSize = tam
        typeface = Typeface.create(if (serifa) Typeface.SERIF else Typeface.SANS_SERIF, if (negrito) Typeface.BOLD else Typeface.NORMAL)
    }
    fun cabe(texto: String, p: Paint, largura: Float): String {
        if (p.measureText(texto) <= largura) return texto
        var t = texto
        while (t.length > 1 && p.measureText("$t…") > largura) t = t.dropLast(1)
        return "$t…"
    }

    c.drawText("RANKING", 64f, 96f, tinta(limao, 30f, negrito = true))
    c.drawText(cabe(titulo, tinta(papel, 64f, true, true), 950f), 64f, 172f, tinta(papel, 64f, negrito = true, serifa = true))
    c.drawText(cabe(subtitulo, tinta(areia, 34f), 950f), 64f, 224f, tinta(areia, 34f))

    val pNome = tinta(papel, 40f); val pPontos = tinta(papel, 44f, negrito = true)
    val pNum = tinta(papel, 40f, negrito = true)
    if (linhas.isEmpty()) {
        c.drawText("Ainda não há pontos neste período.", 64f, ALTURA_TOPO + 64f, tinta(areia, 36f))
    }
    linhas.forEachIndexed { i, l ->
        val topo = ALTURA_TOPO + i * ALTURA_LINHA
        val meio = topo + ALTURA_LINHA / 2f
        val primeiro = l.posicao == 1
        if (primeiro) {
            c.drawRoundRect(RectF(40f, topo + 8f, LARGURA - 40f, topo + ALTURA_LINHA - 8f), 24f, 24f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = limao })
        }
        val corTexto = if (primeiro) preto else papel
        pNum.color = corTexto; pNome.color = corTexto; pPontos.color = corTexto
        c.drawText("${l.posicao}", 80f, meio + 14f, pNum)
        c.drawText(cabe(l.nome, pNome, 640f), 180f, meio + 14f, pNome)
        val pts = "${l.pontos} pts"
        c.drawText(pts, LARGURA - 80f - pPontos.measureText(pts), meio + 15f, pPontos)
        if (!primeiro && i < linhas.size - 1) {
            c.drawLine(64f, topo + ALTURA_LINHA.toFloat(), LARGURA - 64f, topo + ALTURA_LINHA.toFloat(),
                Paint().apply { color = linha; strokeWidth = 2f })
        }
    }
    c.drawText("EBD Controle", 64f, altura - 40f, tinta(areia, 28f))
    return bmp
}

/** Grava o PNG no cache do app e abre o seletor de compartilhamento do Android. */
fun compartilharImagem(ctx: Context, bmp: Bitmap) {
    val pasta = File(ctx.cacheDir, "ranking").apply { mkdirs() }
    val arquivo = File(pasta, "ranking.png")
    arquivo.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", arquivo)
    val envio = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(envio, "Compartilhar ranking").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
