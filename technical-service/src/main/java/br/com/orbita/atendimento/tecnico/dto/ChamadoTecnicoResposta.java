package br.com.orbita.atendimento.tecnico.dto;

import br.com.orbita.atendimento.tecnico.modelo.TipoConexao;
import java.time.Instant;
import java.util.UUID;

/** Atributos exatamente como o enunciado define para o chamado técnico, mais as datas de controle. */
public record ChamadoTecnicoResposta(UUID id, String nomeCliente, String descricao,
                                     TipoConexao tipoConexao, Integer velocidadeContratada,
                                     Integer velocidadeInformada, Boolean possuiSinal,
                                     String enderecoInstalacao, Boolean necessitaVisita,
                                     Instant recebidoEm, Instant atualizadoEm) {
}
