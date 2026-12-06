package br.com.orbita.atendimento.tecnico.excecao;

import java.util.List;

/** O diagnóstico enviado no PUT viola uma regra de negócio (e não apenas o formato dos campos). */
public class DiagnosticoInvalidoException extends RuntimeException {

    private final List<Violacao> violacoes;

    public DiagnosticoInvalidoException(List<Violacao> violacoes) {
        super("O diagnóstico técnico informado é inconsistente");
        this.violacoes = List.copyOf(violacoes);
    }

    public List<Violacao> violacoes() {
        return violacoes;
    }
}
