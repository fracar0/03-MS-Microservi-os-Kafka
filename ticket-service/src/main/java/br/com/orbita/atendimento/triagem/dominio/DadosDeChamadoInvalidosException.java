package br.com.orbita.atendimento.triagem.dominio;

import java.util.List;

/** Lançada quando os dados de abertura violam as regras do domínio. Carrega TODAS as violações de uma vez. */
public class DadosDeChamadoInvalidosException extends RuntimeException {

    private final List<Violacao> violacoes;

    public DadosDeChamadoInvalidosException(List<Violacao> violacoes) {
        super("Os dados informados para o chamado são inválidos");
        this.violacoes = List.copyOf(violacoes);
    }

    public List<Violacao> violacoes() {
        return violacoes;
    }
}
