package br.com.orbita.atendimento.financeiro.repositorio;

import br.com.orbita.atendimento.financeiro.modelo.ChamadoFinanceiro;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChamadoFinanceiroRepositorio extends JpaRepository<ChamadoFinanceiro, UUID> {

    List<ChamadoFinanceiro> findAllByOrderByRecebidoEmDesc();

    List<ChamadoFinanceiro> findByDataPagamentoIsNotNullOrderByRecebidoEmDesc();

    List<ChamadoFinanceiro> findByDataPagamentoIsNullOrderByRecebidoEmDesc();
}
