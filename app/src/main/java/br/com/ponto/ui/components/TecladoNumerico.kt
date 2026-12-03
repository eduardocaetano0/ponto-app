package br.com.ponto.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.ponto.ui.theme.AcaiEscuro
import br.com.ponto.ui.theme.Branco
import br.com.ponto.ui.theme.Erro
import br.com.ponto.ui.theme.LilasMedio
import br.com.ponto.ui.theme.Numeros
import br.com.ponto.ui.theme.Roxo
import br.com.ponto.ui.theme.Verde

private val Canto = RoundedCornerShape(14.dp)

/** Visor + teclado 0–9, apagar e confirmar. Usado na matrícula e no CPF. */
@Composable
fun TecladoNumerico(
    digitos: String,
    vazio: String,
    erroContador: Int,
    temErro: Boolean,
    onDigito: (Char) -> Unit,
    onApagar: () -> Unit,
    onConfirmar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Mostra bolinhas no lugar dos números (CPF), para quem está do lado não ler. */
    mascarar: Boolean = false,
) {
    val tremor = remember { Animatable(0f) }
    LaunchedEffect(erroContador) {
        if (erroContador > 0) {
            tremor.animateTo(0f, keyframes {
                durationMillis = 320
                -14f at 50; 14f at 120; -9f at 190; 6f at 250; 0f at 320
            })
        }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Visor
        Surface(
            shape = Canto,
            color = Branco,
            border = BorderStroke(2.dp, if (temErro) Erro else LilasMedio),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.15f)
                .offset(x = tremor.value.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = when {
                        digitos.isEmpty() -> vazio
                        mascarar -> "•".repeat(digitos.length)
                        else -> digitos
                    },
                    color = if (digitos.isEmpty()) LilasMedio else AcaiEscuro,
                    style = Numeros.copy(fontSize = 38.sp, letterSpacing = 8.sp),
                    maxLines = 1,
                )
            }
        }

        listOf("123", "456", "789").forEach { linha ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                linha.forEach { c -> Tecla(onClick = { onDigito(c) }) { TextoTecla(c.toString()) } }
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tecla(cor = LilasMedio, descricao = "Apagar", onClick = onApagar) {
                Icon(Icons.AutoMirrored.Filled.Backspace, null, tint = AcaiEscuro, modifier = Modifier.size(30.dp))
            }
            Tecla(onClick = { onDigito('0') }) { TextoTecla("0") }
            Tecla(cor = Verde, descricao = "Confirmar", onClick = onConfirmar) {
                Icon(Icons.Filled.Check, null, tint = Branco, modifier = Modifier.size(34.dp))
            }
        }
    }
}

@Composable
private fun RowScope.Tecla(
    cor: Color = Roxo,
    descricao: String? = null,
    onClick: () -> Unit,
    conteudo: @Composable () -> Unit,
) {
    val view = LocalView.current
    Surface(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        },
        shape = Canto,
        color = cor,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(if (descricao != null) Modifier.semantics { contentDescription = descricao } else Modifier),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { conteudo() }
    }
}

@Composable
private fun TextoTecla(t: String) {
    Text(t, color = Branco, style = Numeros.copy(fontSize = 28.sp))
}
