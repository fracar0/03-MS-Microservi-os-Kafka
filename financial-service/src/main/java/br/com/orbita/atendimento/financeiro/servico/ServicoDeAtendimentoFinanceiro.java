package br.com.orbita.atendimento.financeiro.servico;

import br.com.orbita.atendimento.financeiro.dto.AtualizacaoFinanceiraRequisicao;
import br.com.orbita.atendimento.financeiro.excecao.ChamadoFinanceiroNaoEncontradoException;
import br.com.orbita.atendimento.financeiro.excecao.CobrancaInvalidaException;
import br.com.orbita.atendimento.financeiro.excecao.Violacao;
import br.com.orbita.atendimento.financeiro.modelo.ChamadoFinanceiro;
import br.com.orbita.atendimento.financeiro.repositorio.ChamadoFinanceiroRepositorio;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso expostos pela API do atendimento financeiro. */
@Service
public class ServicoDeAtendimentoFinanceiro {

    /** "Hoje" para fins de cobrança é o dia no Brasil, e não o dia em UTC. */
    static final ZoneId FUSO_DA_COBRANCA = ZoneId.of("America/Sao_Paulo");

    private final ChamadoFinanceiroRepositorio chamados;
    private final Clock relogio;

    ServicoDeAtendimentoFinanceiro(ChamadoFinanceiroRepositorio chamados, Clock relogio) {
        this.chamados = chamados;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public ChamadoFinanceiro buscar(UUID id) {
        return chamados.findById(id).orElseThrow(() -> new ChamadoFinanceiroNaoEncontradoException(id));
    }

    /**
     * O filtro é opcional. pago=true devolve os que têm dataPagamento, pago=false os que não têm,
     * e sem filtro devolve todos. Sempre do mais recente para o mais antigo.
     */
    @Transactional(readOnly = true)
    public List<ChamadoFinanceiro> listar(Boolean pago) {
        if (pago == null) {
            return chamados.findAllByOrderByRecebidoEmDesc();
        }
        return pago ? chamados.findByDataPagamentoIsNotNullOrderByRecebidoEmDesc()
                : chamados.findByDataPagamentoIsNullOrderByRecebidoEmDesc();
    }

    @Transactional
    public ChamadoFinanceiro atualizar(UUID id, AtualizacaoFinanceiraRequisicao dados) {
        ChamadoFinanceiro chamado = chamados.findById(id)
                .orElseThrow(() -> new ChamadoFinanceiroNaoEncontradoException(id));

        LocalDate hoje = LocalDate.now(relogio.withZone(FUSO_DA_COBRANCA));
        List<Violacao> violacoes = RegrasDeCobranca.validar(dados.dataVencimento(), dados.dataPagamento(),
                dados.formaPagamento(), hoje);
        if (!violacoes.isEmpty()) {
            throw new CobrancaInvalidaException(violacoes);
        }

        chamado.registrarFatura(dados.numeroFatura().trim().toUpperCase(),
                dados.valorFatura(), dados.dataVencimento(), dados.dataPagamento(),
                dados.formaPagamento(), relogio.instant());
        return chamados.save(chamado);
    }
}
