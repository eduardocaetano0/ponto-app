package br.com.ponto.servidor.dominio;

/** Motivo lançado pelo RH num dia sem batida (ou com batida que não vale). */
public enum TipoOcorrencia {
    FOLGA("Folga"),
    FALTA("Falta"),
    ATESTADO("Atestado"),
    TROCA_DE_FOLGA("Troca de folga"),
    FERIAS("Férias"),
    FERIADO("Feriado");

    private final String rotulo;

    TipoOcorrencia(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
