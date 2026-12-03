package br.com.ponto.servidor.dominio;

public enum TipoMarcacao {
    ENTRADA("Entrada"),
    INTERVALO("Intervalo"),
    RETORNO("Retorno do intervalo"),
    SAIDA("Saída");

    private final String rotulo;

    TipoMarcacao(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
