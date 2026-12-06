package br.com.orbita.atendimento.financeiro.controlador;

import br.com.orbita.atendimento.financeiro.dto.AtualizacaoFinanceiraRequisicao;
import br.com.orbita.atendimento.financeiro.dto.ChamadoFinanceiroResposta;
import br.com.orbita.atendimento.financeiro.mapeador.MapeadorChamadoFinanceiro;
import br.com.orbita.atendimento.financeiro.servico.ServicoDeAtendimentoFinanceiro;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chamados/financeiro")
class ChamadoFinanceiroController {

    private final ServicoDeAtendimentoFinanceiro servico;
    private final MapeadorChamadoFinanceiro mapeador;

    ChamadoFinanceiroController(ServicoDeAtendimentoFinanceiro servico, MapeadorChamadoFinanceiro mapeador) {
        this.servico = servico;
        this.mapeador = mapeador;
    }

    /** Atualizar os dados do chamado (preenche os dados da fatura). */
    @PutMapping("/{id}")
    ChamadoFinanceiroResposta atualizar(@PathVariable UUID id,
                                        @Valid @RequestBody AtualizacaoFinanceiraRequisicao corpo) {
        return mapeador.paraResposta(servico.atualizar(id, corpo));
    }

    /** Consultar um chamado financeiro (o enunciado descreve este endpoint como "chamado técnico" por engano). */
    @GetMapping("/{id}")
    ChamadoFinanceiroResposta consultar(@PathVariable UUID id) {
        return mapeador.paraResposta(servico.buscar(id));
    }

    /** Listar chamados financeiros. O filtro "pago" é opcional. */
    @GetMapping
    List<ChamadoFinanceiroResposta> listar(@RequestParam(required = false) Boolean pago) {
        return servico.listar(pago).stream().map(mapeador::paraResposta).toList();
    }
}
