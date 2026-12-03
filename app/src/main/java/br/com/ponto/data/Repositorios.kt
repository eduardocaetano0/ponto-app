package br.com.ponto.data

import android.content.Context
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Cadastro de funcionários.
 * Por enquanto é uma lista fixa de teste; depois vira uma chamada à API (Spring Boot)
 * ou uma tabela local sincronizada pelo admin.
 */
class FuncionarioRepository {
    private val funcionarios = listOf(
        Funcionario(matricula = "0001", nome = "Funcionário Teste", cpfInicio = "1234"),
    )

    fun buscar(matricula: String): Funcionario? {
        val normalizada = matricula.padStart(4, '0')
        return funcionarios.firstOrNull { it.matricula == normalizada }
    }
}

/**
 * Marcações do dia, salvas no próprio aparelho (SharedPreferences).
 * Chave: "2026-12-02|0001|ENTRADA" -> "08:02:15".
 * A interface é pequena de propósito: trocar por Room ou por API depois não mexe nas telas.
 */
class MarcacaoRepository(context: Context) {
    private val prefs = context.getSharedPreferences("marcacoes", Context.MODE_PRIVATE)
    private val formatoHora = DateTimeFormatter.ofPattern("HH:mm:ss")
    // shortcut: fotos ficam só no aparelho, subir para a API quando o back-end existir
    private val pastaFotos = File(context.filesDir, "fotos").apply { mkdirs() }

    private fun chave(dia: LocalDate, matricula: String, tipo: TipoMarcacao) =
        "$dia|$matricula|${tipo.name}"

    fun doDia(matricula: String, dia: LocalDate = LocalDate.now()): Map<TipoMarcacao, LocalTime> =
        TipoMarcacao.entries.mapNotNull { tipo ->
            prefs.getString(chave(dia, matricula, tipo), null)
                ?.let { tipo to LocalTime.parse(it, formatoHora) }
        }.toMap()

    /**
     * Registra a marcação com a foto do rosto. Retorna null se esse tipo já foi marcado hoje.
     * A foto é guardada antes: se falhar (IOException), a marcação não é gravada sem ela.
     */
    fun registrar(matricula: String, tipo: TipoMarcacao, foto: File): LocalTime? {
        val dia = LocalDate.now()
        val k = chave(dia, matricula, tipo)
        if (prefs.contains(k)) return null
        val agora = LocalTime.now().withNano(0)
        val destino = File(pastaFotos, "${dia}_${matricula}_${tipo.name}_${agora.format(formatoArquivo)}.jpg")
        if (!foto.renameTo(destino)) {
            foto.copyTo(destino, overwrite = true)
            foto.delete()
        }
        prefs.edit().putString(k, agora.format(formatoHora)).apply()
        return agora
    }

    private val formatoArquivo = DateTimeFormatter.ofPattern("HHmmss")

    /**
     * Desfaz uma marcação de hoje para o funcionário marcar de novo.
     * A original não some: vai para um histórico de cancelamentos (auditoria / admin).
     */
    fun cancelar(matricula: String, tipo: TipoMarcacao) {
        val k = chave(LocalDate.now(), matricula, tipo)
        val original = prefs.getString(k, null) ?: return
        val linha = "$k|$original|cancelada às ${LocalTime.now().withNano(0).format(formatoHora)}"
        val historico = prefs.getString(CHAVE_CANCELAMENTOS, "").orEmpty()
        prefs.edit()
            .putString(CHAVE_CANCELAMENTOS, if (historico.isEmpty()) linha else "$historico\n$linha")
            .remove(k)
            .apply()
    }

    private companion object {
        const val CHAVE_CANCELAMENTOS = "cancelamentos"
    }
}

/** Funcionário só corrige sozinho uma marcação feita há poucos minutos; depois disso, só o admin. */
val JANELA_CORRECAO: Duration = Duration.ofMinutes(10)

fun podeCorrigir(marcada: LocalTime, agora: LocalTime = LocalTime.now()): Boolean =
    !agora.isBefore(marcada) && Duration.between(marcada, agora) <= JANELA_CORRECAO
