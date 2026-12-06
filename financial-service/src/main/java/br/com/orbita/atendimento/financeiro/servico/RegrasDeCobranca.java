package br.com.orbita.atendimento.financeiro.servico;

import br.com.orbita.atendimento.financeiro.excecao.Violacao;
import br.com.orbita.atendimento.financeiro.modelo.FormaPagamento;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras de negócio da fatura, sem nenhuma dependência de Spring.
 *
 * 1. dataPagamento não pode estar no futuro, pagamento é algo que já aconteceu.
 * 2. Se há dataPagamento, a formaPagamento é obrigatória (não existe pagamento sem meio).
 * 3. O contrário vale, formaPagamento sem dataPagamento é aceita (cliente combinou o meio, ainda não pagou).
 * 4. Pagar depois do vencimento é aceito, é o caso comum de fatura em atraso, e não um erro.
 * 5. Pagar antes do vencimento também é aceito, mas com limite de 12 meses de antecedência,
 *    acima disso é quase certamente um erro de digitação.
 */
final class RegrasDeCobranca {

    static final int ANTECIPACAO_MAXIMA_EM_MESES = 12;

    private RegrasDeCobranca() {
    }

    static List<Violacao> validar(LocalDate dataVencimento, LocalDate dataPagamento,
                                  FormaPagamento formaPagamento, LocalDate hoje) {
        List<Violacao> violacoes = new ArrayList<>();

        if (dataPagamento != null) {
            if (dataPagamento.isAfter(hoje)) {
                violacoes.add(new Violacao("dataPagamento", "não pode estar no futuro"));
            }
            if (formaPagamento == null) {
                violacoes.add(new Violacao("formaPagamento",
                        "é obrigatória quando a fatura tem data de pagamento (PIX, BOLETO ou CARTAO)"));
            }
            if (dataVencimento != null
                    && dataPagamento.isBefore(dataVencimento.minusMonths(ANTECIPACAO_MAXIMA_EM_MESES))) {
                violacoes.add(new Violacao("dataPagamento",
                        "não pode ser mais de " + ANTECIPACAO_MAXIMA_EM_MESES + " meses anterior ao vencimento"));
            }
        }
        return violacoes;
    }
}
