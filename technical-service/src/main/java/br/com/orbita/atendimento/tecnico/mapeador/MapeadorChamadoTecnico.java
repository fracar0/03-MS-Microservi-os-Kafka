package br.com.orbita.atendimento.tecnico.mapeador;

import br.com.orbita.atendimento.tecnico.dto.ChamadoTecnicoResposta;
import br.com.orbita.atendimento.tecnico.modelo.ChamadoTecnico;
import org.springframework.stereotype.Component;

/** Converte a entidade no DTO de resposta. A entidade nunca sai direto pela API. */
@Component
public class MapeadorChamadoTecnico {

    public ChamadoTecnicoResposta paraResposta(ChamadoTecnico c) {
        return new ChamadoTecnicoResposta(c.getId(), c.getNomeCliente(), c.getDescricao(),
                c.getTipoConexao(), c.getVelocidadeContratada(), c.getVelocidadeInformada(),
                c.getPossuiSinal(), c.getEnderecoInstalacao(), c.getNecessitaVisita(),
                c.getRecebidoEm(), c.getAtualizadoEm());
    }
}
