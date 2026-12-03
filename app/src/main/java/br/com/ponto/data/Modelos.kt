package br.com.ponto.data

data class Funcionario(
    val matricula: String,
    val nome: String,
    /** Só os 4 primeiros dígitos do CPF, que é o que o terminal confere. */
    val cpfInicio: String,
)

enum class TipoMarcacao(val rotulo: String, val confirmacao: String) {
    ENTRADA("Entrada", "Entrada registrada"),
    INTERVALO("Intervalo", "Intervalo registrado"),
    RETORNO("Retorno do intervalo", "Retorno registrado"),
    SAIDA("Saída", "Saída registrada"),
}
