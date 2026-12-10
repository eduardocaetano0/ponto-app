package br.com.ponto.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import br.com.ponto.data.podeCorrigir
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.ponto.data.TipoMarcacao
import br.com.ponto.ui.theme.AcaiEscuro
import br.com.ponto.ui.theme.Branco
import br.com.ponto.ui.theme.Roxo
import br.com.ponto.ui.theme.Verde
import br.com.ponto.ui.theme.VerdeClaro
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val fmt = DateTimeFormatter.ofPattern("HH:mm:ss")

private fun icone(t: TipoMarcacao): ImageVector = when (t) {
    TipoMarcacao.ENTRADA -> Icons.AutoMirrored.Filled.Login
    TipoMarcacao.INTERVALO -> Icons.Filled.LocalCafe
    TipoMarcacao.RETORNO -> Icons.Filled.Restore
    TipoMarcacao.SAIDA -> Icons.AutoMirrored.Filled.Logout
}

/** Grade 2x2: Entrada, Intervalo, Retorno do intervalo, Saída. Batido = verde e bloqueado; o resto diz "Não batido". */
@Composable
fun GradeMarcacoes(
    feitas: Map<TipoMarcacao, LocalTime>,
    onMarcar: (TipoMarcacao) -> Unit,
    onDesfazer: (TipoMarcacao) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tipos = TipoMarcacao.entries
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tipos.chunked(2).forEach { par ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                par.forEach { tipo ->
                    val hora = feitas[tipo]
                    BotaoMarcacao(
                        tipo = tipo,
                        hora = hora,
                        onClick = { onMarcar(tipo) },
                        onDesfazer = { onDesfazer(tipo) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun BotaoMarcacao(
    tipo: TipoMarcacao,
    hora: LocalTime?,
    onClick: () -> Unit,
    onDesfazer: () -> Unit,
    modifier: Modifier,
) {
    val forma = RoundedCornerShape(18.dp)
    if (hora == null) {
        Surface(onClick = onClick, shape = forma, color = Roxo, contentColor = Branco, modifier = modifier) {
            ConteudoBotao(icone(tipo), tipo.rotulo) {
                // Deixa claro, junto dos verdes, o que ainda falta bater hoje.
                Text("Não batido", style = MaterialTheme.typography.bodyMedium, color = Branco.copy(alpha = 0.85f))
            }
        }
        return
    }
    // Já marcado: não clica de novo; só mostra "Corrigir" enquanto estiver no prazo.
    val corrigivel = podeCorrigir(hora)
    Surface(
        shape = forma,
        color = VerdeClaro,
        contentColor = Verde,
        border = BorderStroke(2.dp, Verde),
        modifier = modifier,
    ) {
        ConteudoBotao(if (corrigivel) null else Icons.Filled.CheckCircle, tipo.rotulo) {
            Text("Batido às ${hora.format(fmt)}", style = MaterialTheme.typography.bodyMedium)
            if (corrigivel) {
                TextButton(
                    onClick = onDesfazer,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Roxo),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Corrigir", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ConteudoBotao(icone: ImageVector?, rotulo: String, extra: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icone != null) {
            Icon(icone, contentDescription = null, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(6.dp))
        }
        Text(rotulo, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        extra()
    }
}

/** Tela de confirmação depois de marcar. Volta sozinha para o início. */
@Composable
fun Confirmacao(
    tipo: TipoMarcacao,
    hora: LocalTime,
    nome: String,
    onDesfazer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val escala = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        escala.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(120.dp).scale(escala.value).background(Verde, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, null, tint = Branco, modifier = Modifier.size(70.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(tipo.confirmacao, style = MaterialTheme.typography.headlineMedium, color = AcaiEscuro)
        Text("às ${hora.format(fmt)}", style = MaterialTheme.typography.titleLarge, color = Verde)
        Spacer(Modifier.height(4.dp))
        Text(nome, style = MaterialTheme.typography.bodyLarge, color = AcaiEscuro)
        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = onDesfazer,
            border = BorderStroke(1.5.dp, Roxo),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Roxo),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.Undo, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Marquei errado, desfazer", style = MaterialTheme.typography.labelLarge)
        }
    }
}
