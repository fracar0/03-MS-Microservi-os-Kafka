package br.com.orbita.atendimento.tecnico.excecao;

/** Um problema encontrado em um campo, descrito para quem chamou a API. */
public record Violacao(String campo, String problema) {
}
