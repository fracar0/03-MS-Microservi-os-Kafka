package br.com.orbita.atendimento.triagem.adaptador.entrada.rest;

import br.com.orbita.atendimento.triagem.dominio.Violacao;
import java.time.Instant;
import java.util.List;

/**
 * Formato único de erro da API.
 * "codigo" é um texto estável para programas, "mensagem" é para pessoas.
 */
public record RespostaDeErro(Instant momento, int status, String codigo, String mensagem,
                             String caminho, List<Violacao> violacoes) {
}
