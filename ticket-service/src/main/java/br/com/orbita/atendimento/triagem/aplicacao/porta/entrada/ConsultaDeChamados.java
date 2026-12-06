package br.com.orbita.atendimento.triagem.aplicacao.porta.entrada;

import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.StatusChamado;
import java.util.List;
import java.util.UUID;

/** Porta de entrada para as consultas, que nunca alteram nada. */
public interface ConsultaDeChamados {

    Chamado buscar(UUID id);

    /** Os dois filtros são opcionais. Resultado do mais novo para o mais antigo. */
    List<Chamado> listar(CategoriaChamado categoria, StatusChamado status);

    List<EventoDeHistorico> historico(UUID id);
}
