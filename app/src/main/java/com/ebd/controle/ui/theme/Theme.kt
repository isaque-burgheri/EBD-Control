package com.ebd.controle.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ebd.controle.R

/* =====================================================================
 * FONTES — pareamento editorial da marca
 *  - Playfair Display: serifa didone, voz das manchetes (com itálico para
 *    destacar UMA palavra-chave). É a fonte "revista premium".
 *  - Geist: sans geométrica moderna, voz do corpo, dados, labels e kickers.
 *  Ambas são fontes VARIÁVEIS (eixo wght): um único .ttf cobre os pesos.
 *  Registramos cada peso via FontVariation(weight) — jeito correto de
 *  interpolar o peso numa fonte variável. O itálico da Playfair vem de um
 *  arquivo próprio, registrado com FontStyle.Italic.
 * ===================================================================== */
@OptIn(ExperimentalTextApi::class)
private fun geist(peso: Int, w: FontWeight) = Font(
    R.font.geist,
    weight = w,
    variationSettings = FontVariation.Settings(FontVariation.weight(peso))
)

@OptIn(ExperimentalTextApi::class)
private fun playfair(peso: Int, w: FontWeight, italic: Boolean = false) = Font(
    if (italic) R.font.playfair_display_italic else R.font.playfair_display,
    weight = w,
    style = if (italic) FontStyle.Italic else FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(peso))
)

/** Sans de corpo, dados e kickers. */
val GeistFamily = FontFamily(
    geist(300, FontWeight.Light),
    geist(400, FontWeight.Normal),
    geist(500, FontWeight.Medium),
    geist(600, FontWeight.SemiBold),
    geist(700, FontWeight.Bold)
)

/** Serifa editorial das manchetes (Playfair mínimo é 400 — sem light). */
val PlayfairFamily = FontFamily(
    playfair(400, FontWeight.Normal),
    playfair(500, FontWeight.Medium),
    playfair(600, FontWeight.SemiBold),
    playfair(700, FontWeight.Bold),
    playfair(400, FontWeight.Normal, italic = true),
    playfair(500, FontWeight.Medium, italic = true),
    playfair(600, FontWeight.SemiBold, italic = true)
)

/* =====================================================================
 * PALETA DA MARCA  (extraída do manual — preto quente + verde-limão)
 *  Regra de ouro: o verde-limão é A assinatura, usado SEMPRE com parcimônia.
 *  No tema claro ele aparece só como PREENCHIMENTO (atrás de texto preto:
 *  pílula do nav, FAB, toggle ligado) — nunca como texto/ícone sobre branco,
 *  onde teria contraste fraco. No tema escuro o limão brilha e vira o acento
 *  principal (texto, ícones, números de destaque).
 *  Nada de azul. Nada de preto frio/digital — o preto é quente (#1A1615).
 * ===================================================================== */
private val PretoCS      = Color(0xFF1A1615) // preto quente — fundo dominante
private val Lima         = Color(0xFFD9E4DC) // sálvia clara: preenchimento de destaque no tema claro
private val LimaClara    = Color(0xFFE6EEE8) // variação ainda mais suave
private val SalviaEscuro = Color(0xFFA9C98A) // sálvia: acento do tema escuro (antes, o limão)
private val Branco        = Color(0xFFFFFFFF)
private val Papel        = Color(0xFFF6F2EA) // papel da marca: fundo do tema claro
private val PapelAlto    = Color(0xFFFFFCF5) // cartão: um tom acima do papel
private val Floresta     = Color(0xFF0F352B) // verde escuríssimo institucional
private val Petroleo     = Color(0xFF243833) // verde-petróleo editorial
private val Musgo        = Color(0xFF274E13) // verde-musgo: destaque legível no claro
private val Grafite      = Color(0xFF5E5850) // texto de apoio / metadados
private val CinzaClaro   = Color(0xFFEFEFEF)

/* ---------------------------------------------------------------------
 * PALETA NOTURNA "PRETO QUENTE"
 *  Antes era tinta-violeta com índigo/lilás em tudo — o sinal clássico de
 *  UI "feita com IA". Agora o escuro segue a mesma voz do claro: neutros
 *  quentes (o preto da marca, #1A1615, com leve tom de papel queimado) e o
 *  verde-limão como ÚNICO acento. A cor mora no conteúdo; o cromo fica quieto.
 * ------------------------------------------------------------------- */
private val TintaFundo     = PretoCS           // preto quente da marca: fundo dominante
private val SuperficieEsc      = Color(0xFF231E1C) // card
private val SuperficieEscVar   = Color(0xFF2E2826) // um tom acima
private val LinhaEsc           = Color(0xFF3D3633) // linha fina, sem peso
private val BrancoLunar        = Color(0xFFF1ECE2) // texto: papel, não branco puro
private val CinzaLilasEsc      = Color(0xFFA8A194) // metadados/labels (cinza areia)

// acentos do escuro: limão da marca + areia como apoio
private val Periwinkle     = SalviaEscuro          // AÇÃO (texto e fill): a sálvia
private val PeriwinkleInk  = PretoCS               // conteúdo sobre o limão
private val IndigoProfundo = Color(0xFF2A3A2F)    // verde escuro — pílula/realce
private val LavandaSuave   = Color(0xFFD9D0BC)    // areia — acento sereno
private val LavandaClara   = Color(0xFFC9E0B0)    // sálvia clara — texto sobre o verde escuro
private val VioletaContainer = Color(0xFF26231F)  // card de destaque (visitantes)
private val MintSereno     = Color(0xFFB6D79B)    // verde-folha — só sinal POSITIVO
private val LavandaNeutra  = Color(0xFFCFC6B2)    // acento informativo (areia)

// estados (a marca evita vermelho, então usamos um tijolo quente e discreto)
private val TijoloClaro  = Color(0xFFB5472F)
private val TerracotaEsc = Color(0xFFE0A08C)

/* ---- Tema CLARO: papel, preto quente como ação, limão só como preenchimento ----
 * Todos os `surfaceContainer*` são definidos: sem eles, cartões, diálogos e menus
 * caem nos tons padrão do Material, que puxam para o lilás. */
private val LightColors = lightColorScheme(
    primary = PretoCS,
    onPrimary = Papel,
    primaryContainer = Lima,
    onPrimaryContainer = Floresta,
    secondary = Petroleo,
    onSecondary = Branco,
    secondaryContainer = Color(0xFFEBE5D8),
    onSecondaryContainer = PretoCS,
    tertiary = Musgo,
    onTertiary = Branco,
    tertiaryContainer = LimaClara,
    onTertiaryContainer = PretoCS,
    background = Papel,
    onBackground = PretoCS,
    surface = PapelAlto,
    onSurface = PretoCS,
    surfaceVariant = Color(0xFFEDE8DD),
    onSurfaceVariant = Grafite,
    surfaceDim = Color(0xFFE5DFD2),
    surfaceBright = PapelAlto,
    surfaceContainerLowest = PapelAlto,
    surfaceContainerLow = PapelAlto,
    surfaceContainer = Color(0xFFF1ECE1),
    surfaceContainerHigh = Color(0xFFEDE8DD),
    surfaceContainerHighest = Color(0xFFE8E2D5),
    surfaceTint = PretoCS,
    inverseSurface = PretoCS,
    inverseOnSurface = Papel,
    inversePrimary = SalviaEscuro,
    outline = Color(0xFF8C857A),
    outlineVariant = Color(0xFFDDD6C8),
    scrim = PretoCS,
    error = TijoloClaro,
    onError = Branco,
    errorContainer = Color(0xFFF6DDD6),
    onErrorContainer = Color(0xFF5A1B12)
)

/* ---- Tema ESCURO: preto quente, limão como ação, areia como voz ---- */
private val DarkColors = darkColorScheme(
    primary = Periwinkle,                    // botões/seleção em limão...
    onPrimary = PeriwinkleInk,               // ...com conteúdo preto
    primaryContainer = IndigoProfundo,       // pílula de nav = oliva escuro
    onPrimaryContainer = LavandaClara,       // ícone/texto limão pálido na pílula
    secondary = LavandaSuave,
    onSecondary = PeriwinkleInk,
    secondaryContainer = VioletaContainer,   // card de destaque (visitantes)
    onSecondaryContainer = LavandaClara,
    tertiary = LavandaSuave,
    onTertiary = PeriwinkleInk,
    tertiaryContainer = Color(0xFF34301F),
    onTertiaryContainer = LavandaClara,
    background = TintaFundo,
    onBackground = BrancoLunar,
    surface = SuperficieEsc,
    onSurface = BrancoLunar,
    surfaceVariant = SuperficieEscVar,
    onSurfaceVariant = CinzaLilasEsc,
    surfaceTint = Periwinkle,
    surfaceDim = TintaFundo,
    surfaceBright = Color(0xFF3A3330),
    surfaceContainerLowest = Color(0xFF151211),
    surfaceContainerLow = SuperficieEsc,
    surfaceContainer = Color(0xFF272220),
    surfaceContainerHigh = SuperficieEscVar,
    surfaceContainerHighest = Color(0xFF38312E),
    inverseSurface = BrancoLunar,
    inverseOnSurface = PretoCS,
    outline = Color(0xFF7D746C),
    outlineVariant = LinhaEsc,
    inversePrimary = IndigoProfundo,
    scrim = Color.Black,
    error = TerracotaEsc,
    onError = PeriwinkleInk,
    errorContainer = Color(0xFF5A2A1E),
    onErrorContainer = Color(0xFFF6DDD6)
)

/* =====================================================================
 * ACENTOS SEMÂNTICOS QUE RESPEITAM O TEMA
 *  As telas usam Azul/Verde/Vermelho como cor de faixa dos cards e barras
 *  de gráfico. Mantemos os MESMOS nomes (nada nas telas quebra), mas agora
 *  apontando para a paleta da marca — SEM azul real (a marca proíbe azul).
 *  No claro usamos verdes escuros legíveis sobre branco; no escuro o limão
 *  pode aparecer como número/heroi porque tem ótimo contraste.
 * ===================================================================== */
val Azul: Color   // acento neutro/informativo (verde-petróleo no claro; areia no escuro)
    @Composable @ReadOnlyComposable get() =
        if (LocalAppBrushes.current.escuro) LavandaNeutra else Petroleo
val Verde: Color  // positivo (musgo legível no claro; verde-folha no escuro)
    @Composable @ReadOnlyComposable get() =
        if (LocalAppBrushes.current.escuro) MintSereno else Musgo
val Vermelho: Color // negativo/erro, em tom quente alinhado à paleta
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error

/** Cor de destaque da marca — preenchimento de pílula, marcação, chip e texto sobre o bloco
 *  escuro. Sálvia clara no tema claro, sálvia média no escuro. Use sempre com [RealceConteudo]. */
val Realce: Color
    @Composable @ReadOnlyComposable get() = if (LocalAppBrushes.current.escuro) SalviaEscuro else Lima

/** Conteúdo sobre [Realce]: verde-floresta no claro, preto quente no escuro. No claro, é também
 *  a cor do bloco de destaque do Início. */
val RealceConteudo: Color
    @Composable @ReadOnlyComposable get() = if (LocalAppBrushes.current.escuro) PretoCS else Floresta

/* Fundo chapado: a marca não usa degradê. */
data class AppBrushes(val fundo: Brush, val escuro: Boolean)

val LocalAppBrushes = staticCompositionLocalOf {
    AppBrushes(SolidColor(Papel), false)
}

private fun brushesClaro() = AppBrushes(fundo = SolidColor(Papel), escuro = false)

private fun brushesEscuro() = AppBrushes(fundo = SolidColor(TintaFundo), escuro = true)

/* =====================================================================
 * TIPOGRAFIA
 *  Manchetes/títulos em Playfair Display (sempre — claro e escuro), com
 *  kerning levemente apertado nos tamanhos grandes. Corpo, dados, labels e
 *  kickers em Geist. Kickers (labelSmall) em tracking largo, caixa alta
 *  aplicada no texto pela própria tela/Componente.
 * ===================================================================== */
private fun tipografia(): Typography {
    val titulo = PlayfairFamily
    val corpo = GeistFamily
    return Typography(
        displaySmall = TextStyle(
            fontFamily = titulo,
            fontWeight = FontWeight.Medium,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.5).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = titulo,
            fontWeight = FontWeight.Medium,
            fontSize = 27.sp,
            lineHeight = 33.sp,
            letterSpacing = (-0.3).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = titulo,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            letterSpacing = (-0.2).sp
        ),
        titleLarge = TextStyle(
            fontFamily = titulo,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp
        ),
        titleMedium = TextStyle(
            fontFamily = corpo,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            letterSpacing = 0.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = corpo,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.1.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = corpo,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        bodySmall = TextStyle(
            fontFamily = corpo,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 17.sp
        ),
        labelLarge = TextStyle(
            fontFamily = corpo,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            letterSpacing = 0.2.sp
        ),
        labelMedium = TextStyle(
            fontFamily = corpo,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.4.sp
        ),
        // Kicker / eyebrow: caixa alta + tracking largo (aplicado no uso)
        labelSmall = TextStyle(
            fontFamily = corpo,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.6.sp
        )
    )
}

@Composable
fun EBDTheme(useDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (useDark) DarkColors else LightColors
    val brushes = if (useDark) brushesEscuro() else brushesClaro()

    CompositionLocalProvider(LocalAppBrushes provides brushes) {
        MaterialTheme(
            colorScheme = colors,
            typography = tipografia(),
            content = content
        )
    }
}
