package br.com.orbita.atendimento.tecnico.dto;

import br.com.orbita.atendimento.tecnico.modelo.TipoConexao;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Corpo do PUT /api/chamados/tecnico/{id}.
 *
 * Id, nomeCliente e descricao NÃO são aceitos aqui, eles pertencem à mensagem original do
 * Kafka. Se vierem no corpo, são simplesmente ignorados.
 *
 * necessitaVisita é opcional. Quando omitido, o serviço calcula o valor a partir do diagnóstico.
 */
public record AtualizacaoTecnicaRequisicao(
        @NotNull(message = "é obrigatório (FIBRA, RADIO ou CABO)")
        TipoConexao tipoConexao,

        @NotNull(message = "é obrigatória")
        @Min(value = 1, message = "deve ser de pelo menos 1 Mbps")
        @Max(value = 10000, message = "deve ser de no máximo 10000 Mbps")
        Integer velocidadeContratada,

        @NotNull(message = "é obrigatória")
        @PositiveOrZero(message = "não pode ser negativa")
        @Max(value = 20000, message = "deve ser de no máximo 20000 Mbps")
        Integer velocidadeInformada,

        @NotNull(message = "é obrigatório")
        Boolean possuiSinal,

        @Size(max = 200, message = "deve ter no máximo 200 caracteres")
        String enderecoInstalacao,

        Boolean necessitaVisita) {
}
