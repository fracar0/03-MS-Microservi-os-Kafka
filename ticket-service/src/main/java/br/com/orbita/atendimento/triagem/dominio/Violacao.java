package br.com.orbita.atendimento.triagem.dominio;

/** Um problema encontrado em um campo, descrito para quem chamou a API. */
public record Violacao(String campo, String problema) {
}
