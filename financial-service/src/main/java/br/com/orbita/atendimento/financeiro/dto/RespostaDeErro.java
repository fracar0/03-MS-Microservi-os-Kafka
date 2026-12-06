package br.com.orbita.atendimento.financeiro.dto;

import br.com.orbita.atendimento.financeiro.excecao.Violacao;
import java.time.Instant;
import java.util.List;

/** Formato único de erro da API. "codigo" é para programas, "mensagem" é para pessoas. */
public record RespostaDeErro(Instant momento, int status, String codigo, String mensagem,
                             String caminho, List<Violacao> violacoes) {
}
