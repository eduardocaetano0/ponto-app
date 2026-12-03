package br.com.ponto.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.ponto.data.Funcionario
import br.com.ponto.data.FuncionarioRepository
import br.com.ponto.data.MarcacaoRepository
import br.com.ponto.data.TipoMarcacao
import br.com.ponto.data.podeCorrigir
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.time.LocalTime

enum class Etapa { MATRICULA, CPF, MARCACAO, FOTO, CONFIRMADO }

data class PontoUiState(
    val etapa: Etapa = Etapa.MATRICULA,
    val digitos: String = "",
    val funcionario: Funcionario? = null,
    val marcacoesHoje: Map<TipoMarcacao, LocalTime> = emptyMap(),
    val erro: String? = null,
    /** Muda a cada erro para disparar a animação de "tremer" o visor. */
    val erroContador: Int = 0,
    val ultima: Pair<TipoMarcacao, LocalTime>? = null,
    /** O que a pessoa escolheu marcar e está aguardando a foto. */
    val escolhido: TipoMarcacao? = null,
)

class PontoViewModel(app: Application) : AndroidViewModel(app) {

    private val funcionarios = FuncionarioRepository()
    private val marcacoes = MarcacaoRepository(app)

    var state by mutableStateOf(PontoUiState())
        private set

    private val limite get() = if (state.etapa == Etapa.CPF) 4 else 6

    fun digitar(d: Char) {
        val s = state
        if (s.etapa != Etapa.MATRICULA && s.etapa != Etapa.CPF) return
        if (s.digitos.length >= limite) return
        state = s.copy(digitos = s.digitos + d, erro = null)

        // CPF confere sozinho ao chegar no 4º número (pequena pausa para o dígito aparecer)
        if (state.etapa == Etapa.CPF && state.digitos.length == 4) {
            viewModelScope.launch {
                delay(180)
                confirmar()
            }
        }
    }

    fun apagar() {
        val s = state
        if (s.digitos.isEmpty()) return
        state = s.copy(digitos = s.digitos.dropLast(1), erro = null)
    }

    fun confirmar() {
        val s = state
        when (s.etapa) {
            Etapa.MATRICULA -> {
                if (s.digitos.isEmpty()) return falhar("Digite sua matrícula")
                val f = funcionarios.buscar(s.digitos)
                    ?: return falhar("Matrícula não encontrada")
                state = PontoUiState(etapa = Etapa.CPF, funcionario = f)
            }

            Etapa.CPF -> {
                val f = s.funcionario ?: return reiniciar()
                if (s.digitos.length < 4) return falhar("Digite os 4 números")
                if (s.digitos != f.cpfInicio) return falhar("CPF não confere")
                state = PontoUiState(
                    etapa = Etapa.MARCACAO,
                    funcionario = f,
                    marcacoesHoje = marcacoes.doDia(f.matricula),
                )
            }

            else -> Unit
        }
    }

    /** Escolheu Entrada/Intervalo/...: antes de registrar, pede a foto do rosto. */
    fun escolher(tipo: TipoMarcacao) {
        val s = state
        if (s.etapa != Etapa.MARCACAO || tipo in s.marcacoesHoje) return
        state = s.copy(etapa = Etapa.FOTO, escolhido = tipo, erro = null)
    }

    /** Foto aprovada pelo funcionário: grava a marcação com ela. */
    fun enviarFoto(foto: File) {
        val s = state
        val f = s.funcionario ?: return
        val tipo = s.escolhido ?: return
        if (s.etapa != Etapa.FOTO) return
        val hora = try {
            marcacoes.registrar(f.matricula, tipo, foto)
        } catch (e: IOException) {
            return falhar("Não foi possível salvar a foto. Tente de novo.")
        } ?: return falhar("${tipo.rotulo} já foi marcada hoje")
        state = s.copy(
            etapa = Etapa.CONFIRMADO,
            marcacoesHoje = s.marcacoesHoje + (tipo to hora),
            ultima = tipo to hora,
            escolhido = null,
            erro = null,
        )
    }

    /** Câmera não abriu ou foto falhou: mostra o motivo no painel. */
    fun erroCamera(msg: String) = falhar(msg)

    /** Desfaz a marcação e volta para a grade, com o botão liberado de novo. */
    fun desfazer(tipo: TipoMarcacao) {
        val s = state
        val f = s.funcionario ?: return
        val hora = s.marcacoesHoje[tipo] ?: return
        if (!podeCorrigir(hora)) return falhar("Prazo para corrigir acabou. Fale com o gerente.")
        marcacoes.cancelar(f.matricula, tipo)
        state = s.copy(etapa = Etapa.MARCACAO, marcacoesHoje = s.marcacoesHoje - tipo, ultima = null, erro = null)
    }

    fun reiniciar() {
        state = PontoUiState()
    }

    private fun falhar(msg: String) {
        state = state.copy(digitos = "", erro = msg, erroContador = state.erroContador + 1)
    }
}
