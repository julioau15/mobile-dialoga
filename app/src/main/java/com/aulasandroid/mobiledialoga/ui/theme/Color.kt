package com.aulasandroid.mobiledialoga.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

// ---------------------------------------------------------------------------
// Cores do Dialoga (claro / escuro)
// Cada cor é um "getter": lê TemaApp.escuro na hora de usar, então todas as telas
// trocam de tema na hora, sem precisar mexer em cada uma. Paleta escura = "Original Dark Mode".
// ---------------------------------------------------------------------------
private fun par(claro: Long, escuro: Long): Color = Color(if (TemaApp.escuro) escuro else claro)

val CorPrimaria: Color get() = par(0xFF7B4FA6, 0xFF8B5BBE)
val CorPrimariaEscura: Color get() = par(0xFF5F3A86, 0xFF6F44A3)
val CorPrimariaClara: Color get() = par(0xFFF3EDF9, 0xFF2A2136)
val CorFundo: Color get() = par(0xFFF5F0FF, 0xFF17111F)
val CorFundoLogin: Color get() = par(0xFFFDFCFF, 0xFF17111F)
val CorSuperficie: Color get() = par(0xFFFFFFFF, 0xFF1F1828) // cards, campos, menus, diálogos
val CorBranco = Color(0xFFFFFFFF) // branco fixo: texto e ícones sobre botões e faixas coloridas
val CorTexto: Color get() = par(0xFF1A0F2B, 0xFFF6EFFF)
val CorSecundaria: Color get() = par(0xFF4A4458, 0xFFBAB1C6)
val CorBorda: Color get() = par(0xFFE8DFF0, 0xFF383048)
val CorBordaCard: Color get() = par(0xFFE4DFED, 0xFF383048)
val CorEtapaInativa: Color get() = par(0xFFF0E9F9, 0xFF2A2136)
val CorEtapaInativaTexto: Color get() = par(0xFF706484, 0xFFBAB1C6)
val CorEtapaConcluida: Color get() = par(0xFF059669, 0xFF10B981)
val CorSucesso: Color get() = par(0xFF059669, 0xFF10B981)
val CorSucessoClara: Color get() = par(0xFFECFDF5, 0xFF12332A)
val CorErro: Color get() = par(0xFFDC2626, 0xFFEF4444)

// ---------------------------------------------------------------------------
// Degradês (claro e escuro)
// ---------------------------------------------------------------------------

/** Botões principais e elementos de destaque (roxo -> roxo escuro). */
val BrushBotao: Brush
    get() = Brush.linearGradient(
        listOf(par(0xFF8A5CB8, 0xFF9467C9), par(0xFF6A3F96, 0xFF6F44A3))
    )

/** Faixas e banners de boas-vindas. */
val BrushHero: Brush
    get() = Brush.linearGradient(
        listOf(par(0xFF8E62BF, 0xFF7B4FA6), par(0xFF5F3A86, 0xFF4B2E75))
    )

/** Fundo das telas (lavanda bem suave descendo para rosado; no escuro, roxo quase preto). */
val BrushPagina: Brush
    get() = Brush.verticalGradient(
        listOf(par(0xFFF5F0FF, 0xFF17111F), par(0xFFEFE6FA, 0xFF1E1530))
    )

/** Cards (branco com um toque de lavanda; no escuro, dois tons de superfície). */
val BrushCartao: Brush
    get() = Brush.linearGradient(
        listOf(par(0xFFFFFFFF, 0xFF241C2E), par(0xFFFAF6FF, 0xFF1F1828))
    )

/** Barras de progresso. */
val BrushProgresso: Brush
    get() = Brush.horizontalGradient(
        listOf(par(0xFF9B6FCF, 0xFFB59CE0), par(0xFF7B4FA6, 0xFF8B5BBE))
    )

// ---------------------------------------------------------------------------
// Cores soltas das telas: corTema(claro) devolve a cor do tema atual.
// No claro é a própria cor; no escuro vem da tabela abaixo ou é calculada (fundos claros
// viram fundos escuros, textos escuros viram textos claros, tons médios ganham brilho).
// ---------------------------------------------------------------------------
private val MAPA_ESCURO: Map<Long, Long> = mapOf(
    0xFF7B4FA6 to 0xFF8B5BBE, // roxo principal
    0xFF5F3A86 to 0xFF6F44A3,
    0xFFFFFFFF to 0xFF1F1828, // branco usado como fundo
    0xFFF5F0FF to 0xFF17111F,
    0xFFF7F4FC to 0xFF17111F,
    0xFFF3EDF9 to 0xFF2A2136,
    0xFF1A0F2B to 0xFFF6EFFF,
    0xFF2D1B45 to 0xFFF6EFFF,
    0xFF4A4458 to 0xFFBAB1C6,
    0xFF4A3B5C to 0xFFBAB1C6,
    0xFF6B5A7D to 0xFFBAB1C6,
    0xFF706484 to 0xFFBAB1C6,
    0xFF8A8A99 to 0xFF9C92AB,
    0xFFE8DFF0 to 0xFF383048,
    0xFFE4DFED to 0xFF383048,
    0xFFEFEAF6 to 0xFF383048,
    0xFFEDE9F5 to 0xFF383048,
    0xFFEEEEEE to 0xFF383048,
    0xFFDC2626 to 0xFFEF4444,
    0xFF059669 to 0xFF10B981
)

private val CACHE_ESCURO = HashMap<Long, Color>()

fun corTema(claro: Long): Color {
    if (!TemaApp.escuro) return Color(claro)
    return CACHE_ESCURO.getOrPut(claro) { Color(MAPA_ESCURO[claro] ?: derivarEscuro(claro)) }
}

// Calcula a versão escura de uma cor clara (HSL) quando ela não está na tabela
private fun derivarEscuro(argb: Long): Long {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    val d = max - min
    val s = if (d == 0f) 0f else d / (1f - kotlin.math.abs(2f * l - 1f))
    var h = when {
        d == 0f -> 0f
        max == r -> 60f * (((g - b) / d) % 6f)
        max == g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }
    if (h < 0f) h += 360f

    val (novoS, novoL) = when {
        l >= 0.70f -> minOf(s, 0.35f) to minOf(0.10f + (1f - l) * 1.5f, 0.40f) // fundos e bordas claros
        l <= 0.27f -> s * 0.5f to (1f - l * 0.6f) // textos escuros
        l < 0.60f && s < 0.30f -> s to 0.68f // cinzas médios (textos de apoio)
        l < 0.55f -> s to minOf(l + 0.18f, 0.72f) // cores de destaque (verde, azul, vermelho...)
        else -> s to l
    }
    return hslParaArgb(h, novoS, novoL)
}

private fun hslParaArgb(h: Float, s: Float, l: Float): Long {
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    fun canal(v: Float): Long = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    return 0xFF000000L or (canal(r1) shl 16) or (canal(g1) shl 8) or canal(b1)
}
