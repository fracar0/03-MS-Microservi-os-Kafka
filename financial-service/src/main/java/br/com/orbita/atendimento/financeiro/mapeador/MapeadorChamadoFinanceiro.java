package br.com.orbita.atendimento.financeiro.mapeador;

import br.com.orbita.atendimento.financeiro.dto.ChamadoFinanceiroResposta;
import br.com.orbita.atendimento.financeiro.modelo.ChamadoFinanceiro;
import org.springframework.stereotype.Component;

/** Converte a entidade no DTO de resposta. A entidade nunca sai direto pela API. */
@Component
public class MapeadorChamadoFinanceiro {

    public ChamadoFinanceiroResposta paraResposta(ChamadoFinanceiro c) {
        return new ChamadoFinanceiroResposta(c.getId(), c.getNomeCliente(), c.getDescricao(),
                c.getNumeroFatura(), c.getValorFatura(), c.getDataVencimento(), c.getDataPagamento(),
                c.getFormaPagamento(), c.getRecebidoEm(), c.getAtualizadoEm());
    }
}
