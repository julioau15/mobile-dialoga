package com.aulasandroid.mobiledialoga.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.aulasandroid.mobiledialoga.ui.theme.BrushPagina
import com.aulasandroid.mobiledialoga.ui.theme.BrushProgresso
import com.aulasandroid.mobiledialoga.ui.theme.CorPrimariaClara
import com.aulasandroid.mobiledialoga.ui.theme.CorPrimaria
import com.aulasandroid.mobiledialoga.ui.theme.TemaApp

/** Botão de alternar entre o modo claro e o escuro (sol/lua). A escolha fica salva no aparelho. */
@Composable
fun BotaoTema(modifier: Modifier = Modifier) {
    val escuro = TemaApp.escuro
    IconButton(onClick = { TemaApp.alternar() }, modifier = modifier) {
        Icon(
            imageVector = if (escuro) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
            contentDescription = if (escuro) "Ativar modo claro" else "Ativar modo escuro",
            tint = CorPrimaria,
            modifier = Modifier.size(22.dp)
        )
    }
}

// Inverte o brilho e mantém a cor (equivale a invert(1) + hue-rotate(180deg)): logo e ilustrações
// escuras viram claras no tema escuro, sem mudar de cor.
private val InverterBrilho = ColorMatrix(
    floatArrayOf(
        0.574f, -1.430f, -0.144f, 0f, 255f,
        -0.426f, -0.430f, -0.144f, 0f, 255f,
        -0.426f, -1.430f, 0.856f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
)

/** Filtro para o `colorFilter` das imagens (logo e ilustrações); nulo no tema claro. */
fun filtroImagemTema(): ColorFilter? =
    if (TemaApp.escuro) ColorFilter.colorMatrix(InverterBrilho) else null

/** Fundo degradê das telas (lavanda suave no claro, roxo quase preto no escuro). */
fun Modifier.fundoPagina(): Modifier = background(BrushPagina)

/** Fundo com degradê e formato (cards, botões e faixas). */
fun Modifier.fundoDegrade(brush: Brush, shape: Shape = RectangleShape): Modifier = background(brush, shape)

/** Barra de progresso com degradê (progresso de 0f a 1f). */
@Composable
fun BarraProgressoDegrade(
    progresso: Float,
    modifier: Modifier = Modifier,
    trilho: Color = CorPrimariaClara,
    brush: Brush = BrushProgresso
) {
    val forma = RoundedCornerShape(50)
    Box(modifier = modifier.clip(forma).background(trilho)) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progresso.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(brush, forma)
        )
    }
}
