package br.com.orbita.atendimento.triagem.aplicacao.porta.saida;

import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import java.util.List;
import java.util.UUID;

/** Porta de saída para a linha do tempo dos chamados. */
public interface RepositorioDeHistorico {

    void registrar(EventoDeHistorico evento);

    /** Em ordem cronológica. */
    List<EventoDeHistorico> listarPorChamado(UUID chamadoId);
}
