package br.com.orbita.atendimento.financeiro.excecao;

import java.util.List;

/** Os dados da fatura enviados no PUT violam uma regra de negócio (e não apenas o formato dos campos). */
public class CobrancaInvalidaException extends RuntimeException {

    private final List<Violacao> violacoes;

    public CobrancaInvalidaException(List<Violacao> violacoes) {
        super("Os dados da fatura informados são inconsistentes");
        this.violacoes = List.copyOf(violacoes);
    }

    public List<Violacao> violacoes() {
        return violacoes;
    }
}
