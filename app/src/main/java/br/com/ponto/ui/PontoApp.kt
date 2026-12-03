package br.com.ponto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.ponto.ui.components.Confirmacao
import br.com.ponto.ui.components.GradeMarcacoes
import br.com.ponto.ui.components.PainelRelogio
import br.com.ponto.ui.components.TecladoNumerico
import br.com.ponto.ui.components.TelaFoto
import br.com.ponto.ui.theme.Lilas
import kotlinx.coroutines.delay

private const val TEMPO_INATIVO_MS = 30_000L
// Tempo suficiente para ler e, se errou, tocar em "desfazer".
private const val TEMPO_CONFIRMACAO_MS = 6_000L

@Composable
fun PontoApp(vm: PontoViewModel = viewModel()) {
    val s = vm.state
    var toques by remember { mutableIntStateOf(0) }

    // Ninguém fica "logado" no terminal: sem uso, volta para a matrícula.
    LaunchedEffect(s.etapa, toques) {
        when (s.etapa) {
            Etapa.CPF, Etapa.MARCACAO, Etapa.FOTO -> { delay(TEMPO_INATIVO_MS); vm.reiniciar() }
            Etapa.CONFIRMADO -> { delay(TEMPO_CONFIRMACAO_MS); vm.reiniciar() }
            Etapa.MATRICULA -> Unit
        }
    }

    Row(Modifier.fillMaxSize().background(Lilas)) {
        PainelRelogio(
            state = s,
            onCancelar = vm::reiniciar,
            modifier = Modifier.weight(0.95f).fillMaxHeight(),
        )

        Box(
            Modifier.weight(1.05f).fillMaxHeight().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val area = Modifier.widthIn(max = 520.dp).fillMaxSize()
            when (s.etapa) {
                Etapa.MATRICULA, Etapa.CPF -> TecladoNumerico(
                    digitos = s.digitos,
                    vazio = if (s.etapa == Etapa.CPF) "••••" else "",
                    erroContador = s.erroContador,
                    temErro = s.erro != null,
                    onDigito = { toques++; vm.digitar(it) },
                    onApagar = { toques++; vm.apagar() },
                    onConfirmar = { toques++; vm.confirmar() },
                    modifier = area,
                    mascarar = s.etapa == Etapa.CPF,
                )

                Etapa.MARCACAO -> GradeMarcacoes(
                    feitas = s.marcacoesHoje,
                    onMarcar = { toques++; vm.escolher(it) },
                    onDesfazer = { toques++; vm.desfazer(it) },
                    modifier = area,
                )

                Etapa.FOTO -> s.escolhido?.let { tipo ->
                    TelaFoto(
                        tipo = tipo,
                        onEnviar = { toques++; vm.enviarFoto(it) },
                        onErro = vm::erroCamera,
                        modifier = area,
                    )
                }

                Etapa.CONFIRMADO -> s.ultima?.let { (tipo, hora) ->
                    Confirmacao(tipo, hora, s.funcionario?.nome.orEmpty(), onDesfazer = { vm.desfazer(tipo) }, modifier = area)
                }
            }
        }
    }
}
