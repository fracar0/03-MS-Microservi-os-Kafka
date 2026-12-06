package br.com.orbita.atendimento.financeiro.dto;

import br.com.orbita.atendimento.financeiro.modelo.FormaPagamento;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Corpo do PUT /api/chamados/financeiro/{id}.
 *
 * Id, nomeCliente e descricao NÃO são aceitos aqui, eles pertencem à mensagem original do Kafka.
 * Se vierem no corpo, são simplesmente ignorados.
 *
 * Datas no formato ISO (yyyy-MM-dd). dataPagamento e formaPagamento são opcionais,
 * mas uma exige a outra conforme as regras de cobrança.
 */
public record AtualizacaoFinanceiraRequisicao(
        @NotBlank(message = "é obrigatório")
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9-]{2,29}$",
                message = "deve ter de 3 a 30 caracteres, apenas letras, números e hífen")
        String numeroFatura,

        @NotNull(message = "é obrigatório")
        @DecimalMin(value = "0.01", message = "deve ser maior que zero")
        @DecimalMax(value = "999999.99", message = "deve ser de no máximo 999999.99")
        @Digits(integer = 6, fraction = 2, message = "deve ter no máximo 2 casas decimais")
        BigDecimal valorFatura,

        @NotNull(message = "é obrigatória (formato yyyy-MM-dd)")
        LocalDate dataVencimento,

        LocalDate dataPagamento,

        FormaPagamento formaPagamento) {
}
