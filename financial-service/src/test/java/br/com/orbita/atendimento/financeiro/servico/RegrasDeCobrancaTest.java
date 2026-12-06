package br.com.orbita.atendimento.financeiro.servico;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.orbita.atendimento.financeiro.excecao.Violacao;
import br.com.orbita.atendimento.financeiro.modelo.FormaPagamento;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RegrasDeCobrancaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 6, 15);

    @Test
    void faturaEmAbertoSemPagamentoEhValida() {
        var v = RegrasDeCobranca.validar(HOJE.plusDays(10), null, null, HOJE);

        assertThat(v).isEmpty();
    }

    @Test
    void formaDePagamentoSemDataDePagamentoEhAceita() {
        var v = RegrasDeCobranca.validar(HOJE.plusDays(10), null, FormaPagamento.BOLETO, HOJE);

        assertThat(v).isEmpty();
    }

    @Test
    void pagamentoNoMesmoDiaDeHojeEhAceito() {
        var v = RegrasDeCobranca.validar(HOJE, HOJE, FormaPagamento.PIX, HOJE);

        assertThat(v).isEmpty();
    }

    @Test
    void pagamentoNoFuturoEhRecusado() {
        var v = RegrasDeCobranca.validar(HOJE, HOJE.plusDays(1), FormaPagamento.PIX, HOJE);

        assertThat(v).extracting(Violacao::campo).containsExactly("dataPagamento");
    }

    @Test
    void pagamentoSemFormaDePagamentoEhRecusado() {
        var v = RegrasDeCobranca.validar(HOJE, HOJE, null, HOJE);

        assertThat(v).extracting(Violacao::campo).containsExactly("formaPagamento");
    }

    @Test
    void pagamentoEmAtrasoEhAceito() {
        var v = RegrasDeCobranca.validar(HOJE.minusDays(40), HOJE.minusDays(2), FormaPagamento.CARTAO, HOJE);

        assertThat(v).isEmpty();
    }

    @Test
    void pagamentoAntecipadoDentroDoLimiteEhAceito() {
        var v = RegrasDeCobranca.validar(HOJE.plusMonths(2), HOJE, FormaPagamento.PIX, HOJE);

        assertThat(v).isEmpty();
    }

    @Test
    void pagamentoAntecipadoEmMaisDeDozeMesesEhRecusado() {
        LocalDate vencimento = LocalDate.of(2026, 6, 10);
        // exatamente 12 meses antes ainda passa, um dia a menos passa do limite
        assertThat(RegrasDeCobranca.validar(vencimento, vencimento.minusMonths(12), FormaPagamento.PIX, HOJE)).isEmpty();

        var v = RegrasDeCobranca.validar(vencimento, vencimento.minusMonths(12).minusDays(1), FormaPagamento.PIX, HOJE);

        assertThat(v).extracting(Violacao::campo).containsExactly("dataPagamento");
    }

    @Test
    void variasViolacoesSaoDevolvidasJuntas() {
        var v = RegrasDeCobranca.validar(HOJE, HOJE.plusDays(3), null, HOJE);

        assertThat(v).extracting(Violacao::campo).containsExactlyInAnyOrder("dataPagamento", "formaPagamento");
    }
}
