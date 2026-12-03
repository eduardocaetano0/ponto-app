package br.com.ponto.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Esquema = lightColorScheme(
    primary = Roxo,
    onPrimary = Branco,
    secondary = RoxoVivo,
    onSecondary = Branco,
    background = Lilas,
    onBackground = AcaiEscuro,
    surface = Branco,
    onSurface = AcaiEscuro,
    error = Erro,
    onError = Branco,
)

/** Números com largura fixa: o relógio e o visor não "pulam" quando os dígitos mudam. */
val Numeros = TextStyle(fontFeatureSettings = "tnum", fontWeight = FontWeight.ExtraBold)

private val Tipografia = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp),
)

@Composable
fun PontoTheme(content: @Composable () -> Unit) {
    // Terminal de loja: sempre tema claro, independente do modo escuro do aparelho.
    MaterialTheme(colorScheme = Esquema, typography = Tipografia, content = content)
}
