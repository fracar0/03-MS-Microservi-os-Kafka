package br.com.orbita.atendimento.financeiro.dto;

import br.com.orbita.atendimento.financeiro.modelo.FormaPagamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Atributos exatamente como o enunciado define para o chamado financeiro, mais as datas de controle. */
public record ChamadoFinanceiroResposta(UUID id, String nomeCliente, String descricao,
                                        String numeroFatura, BigDecimal valorFatura,
                                        LocalDate dataVencimento, LocalDate dataPagamento,
                                        FormaPagamento formaPagamento,
                                        Instant recebidoEm, Instant atualizadoEm) {
}
