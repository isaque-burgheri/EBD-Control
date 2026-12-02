package com.ebd.controle.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.ebd.controle.ui.theme.LocalAppBrushes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ebd.controle.data.formatarData
import com.ebd.controle.data.hojeMillis
import com.ebd.controle.data.utcParaDiaLocal
import com.ebd.controle.ui.theme.Realce
import com.ebd.controle.ui.theme.RealceConteudo

/* Raio padrão — editorial, contido (manual de marca usa ~16px). */
private val RaioCard = 16.dp

/**
 * Cores de Switch da marca: quando ligado, trilho verde-limão com polegar
 * preto — o "toggle ON" verde-limão é um recurso visual recorrente da marca.
 * Vale nos dois temas.
 */
@Composable
fun realceSwitchColors(): SwitchColors {
    // Ligado: no claro, trilho verde-floresta com polegar de papel (a sálvia clara quase some no
    // papel); no escuro, trilho sálvia com polegar preto.
    val escuro = LocalAppBrushes.current.escuro
    val trilho = if (escuro) Realce else RealceConteudo
    val polegar = if (escuro) RealceConteudo else Color(0xFFF6F2EA)
    return SwitchDefaults.colors(
        checkedThumbColor = polegar,
        checkedTrackColor = trilho,
        checkedBorderColor = Color.Transparent,
        checkedIconColor = trilho
    )
}

/**
 * Kicker / eyebrow editorial: rótulo curto em CAIXA ALTA com tracking largo,
 * no canto superior do bloco. É uma das assinaturas da marca — sempre 1 a 2
 * palavras, cor de apoio (grafite no claro / cinza quente no escuro).
 */
@Composable
fun Kicker(texto: String, modifier: Modifier = Modifier, cor: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text = texto.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = cor,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dropdown(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val text = options.getOrNull(selectedIndex) ?: ""
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(12.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { i, opt ->
                DropdownMenuItem(text = { Text(opt) }, onClick = { onSelected(i); expanded = false })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, millis: Long?, onPick: (Long) -> Unit, modifier: Modifier = Modifier) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = formatarData(millis),
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        shape = RoundedCornerShape(12.dp),
        trailingIcon = {
            IconButton(onClick = { show = true }) { Icon(Icons.Default.DateRange, contentDescription = "Escolher data") }
        },
        modifier = modifier.fillMaxWidth()
    )
    if (show) {
        val st = rememberDatePickerState(initialSelectedDateMillis = millis ?: hojeMillis())
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let { onPick(it.utcParaDiaLocal()) }
                    show = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancelar") } }
        ) { DatePicker(state = st) }
    }
}

/**
 * Card de número, no estilo "relatório editorial": fundo chapado, borda fina
 * de 1pt (em vez de sombra pesada), uma faixa de acento à esquerda e o número
 * grande em Geist. Leitura rápida, muito respiro. Respeita claro/escuro.
 */
@Composable
fun StatCard(title: String, value: String, subtitle: String = "", accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(RaioCard)
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            // faixa de cor à esquerda (acento contido)
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(4.dp)
                    .background(accent)
            )
            Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp)) {
                Kicker(title)
                Spacer(Modifier.height(8.dp))
                Text(
                    value,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                if (subtitle.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Gráfico de barras editorial: barras chapadas com cantos levemente
 * arredondados e um leve degradê no acento. Combina com os dois temas.
 */
@Composable
fun BarChart(data: List<Pair<String, Float>>, accent: Color, modifier: Modifier = Modifier) {
    if (data.isEmpty()) {
        Text("Sem dados para exibir.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val maxV = data.maxOf { it.second }.coerceAtLeast(1f)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val n = data.size
            val gap = 12.dp.toPx()
            val bottomPad = 4.dp.toPx()
            val bw = ((size.width - gap * (n + 1)) / n).coerceAtLeast(2f)
            val raio = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            data.forEachIndexed { i, pair ->
                val h = (pair.second / maxV) * (size.height - bottomPad)
                val x = gap + i * (bw + gap)
                val top = size.height - bottomPad - h
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(x, top),
                    size = Size(bw, h),
                    cornerRadius = raio
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            data.forEach { pair ->
                Text(
                    pair.first,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Marcação de um toque (P, B, R na chamada). Alvo de 48dp, preenchimento limão quando
 * ligada e contorno sempre visível, para o estado não depender de um tom quase igual
 * ao do fundo. [descricao] é o que o leitor de tela fala, com o nome da pessoa.
 */
@Composable
fun MarcaToggle(letra: String, marcada: Boolean, descricao: String, onToggle: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    val borda = when {
        // `outline` ficava abaixo de 3:1 sobre o cartão, nos dois temas.
        !marcada -> MaterialTheme.colorScheme.onSurfaceVariant
        LocalAppBrushes.current.escuro -> Realce
        else -> RealceConteudo
    }
    Box(
        Modifier
            .size(48.dp)
            .clip(forma)
            .background(if (marcada) Realce else Color.Transparent)
            .border(if (marcada) 2.dp else 1.dp, borda, forma)
            .toggleable(value = marcada, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = descricao },
        contentAlignment = Alignment.Center
    ) {
        Text(
            letra,
            style = MaterialTheme.typography.titleMedium,
            color = if (marcada) RealceConteudo else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/**
 * Confirmação de uma ação que apaga ou descarta. O botão de confirmar usa a cor de erro e
 * o texto diz o QUE será apagado, com o nome — "Excluir?" sozinho não ajuda a quem tocou
 * no ícone errado da linha ao lado.
 */
@Composable
fun ConfirmarAcao(
    titulo: String,
    texto: String,
    rotuloConfirmar: String,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(onClick = onConfirmar) { Text(rotuloConfirmar, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

/** Aviso com um único botão, para quando a ação não pode ser feita. */
@Composable
fun AvisoSimples(titulo: String, texto: String, onFechar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = { TextButton(onClick = onFechar) { Text("Entendi") } }
    )
}

/** Chips de marcação com o mesmo "ligado" da marca: limão com texto preto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun realceChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Realce,
    selectedLabelColor = RealceConteudo
)

/**
 * Abre a conversa do WhatsApp com o texto sugerido; quem toca em enviar é a pessoa.
 * Telefone que não parece brasileiro, ou celular sem WhatsApp instalado, vira um aviso.
 */
fun abrirWhatsApp(ctx: android.content.Context, telefone: String, mensagem: String) {
    val link = com.ebd.controle.data.linkWhatsApp(telefone, mensagem)
    if (link == null) {
        android.widget.Toast.makeText(ctx, "Telefone inválido ou ausente.", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    try {
        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link)))
    } catch (e: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(ctx, "Não foi possível abrir o WhatsApp.", android.widget.Toast.LENGTH_LONG).show()
    }
}
