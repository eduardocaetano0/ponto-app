package br.com.ponto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.ponto.ui.Etapa
import br.com.ponto.ui.PontoUiState
import br.com.ponto.ui.theme.Acai
import br.com.ponto.ui.theme.Branco
import br.com.ponto.ui.theme.Erro
import br.com.ponto.ui.theme.LilasMedio
import br.com.ponto.ui.theme.Numeros
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBR = Locale.forLanguageTag("pt-BR")
private val fmtHora = DateTimeFormatter.ofPattern("HH:mm:ss")
private val fmtData = DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", ptBR)

@Composable
private fun rememberAgora(): State<LocalDateTime> = produceState(LocalDateTime.now()) {
    while (true) {
        value = LocalDateTime.now()
        delay(200)
    }
}

/** Lado esquerdo: data, relógio grande e a orientação de cada etapa. */
@Composable
fun PainelRelogio(
    state: PontoUiState,
    onCancelar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val agora by rememberAgora()

    Column(
        modifier = modifier
            .background(Acai)
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            "Registro de Ponto",
            color = LilasMedio,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth(),
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                agora.format(fmtData).replaceFirstChar { it.uppercase(ptBR) },
                color = LilasMedio,
                style = MaterialTheme.typography.titleMedium,
            )
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                // Relógio ocupa a largura do painel sem quebrar linha
                val tamanho = (maxWidth.value * 0.19f).coerceIn(48f, 120f).sp
                Text(
                    agora.format(fmtHora),
                    color = Branco,
                    style = Numeros.copy(fontSize = tamanho, lineHeight = tamanho),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.heightIn(min = 6.dp))

            state.funcionario?.let {
                Text(it.nome, color = Branco, style = MaterialTheme.typography.titleLarge)
            }
            Text(
                orientacao(state.etapa),
                color = LilasMedio,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.heightIn(min = 10.dp))
            // Espaço reservado para o erro: o layout não pula quando ele aparece
            Text(
                state.erro ?: " ",
                color = Branco,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .background(
                        if (state.erro != null) Erro else Acai,
                        RoundedCornerShape(50),
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        if (state.etapa == Etapa.CPF || state.etapa == Etapa.MARCACAO || state.etapa == Etapa.FOTO) {
            OutlinedButton(
                onClick = onCancelar,
                border = BorderStroke(1.5.dp, LilasMedio),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Branco),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
        } else {
            Spacer(Modifier.heightIn(min = 48.dp))
        }
    }
}

private fun orientacao(etapa: Etapa) = when (etapa) {
    Etapa.MATRICULA -> "Digite seu número de matrícula ao lado"
    Etapa.CPF -> "Agora digite os 4 primeiros números do seu CPF"
    Etapa.MARCACAO -> "Escolha o que deseja registrar"
    Etapa.FOTO -> "Olhe para a câmera e tire uma foto do seu rosto"
    Etapa.CONFIRMADO -> "Tudo certo. Voltando ao início…"
}
