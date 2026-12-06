package br.com.orbita.atendimento.triagem.adaptador.entrada.rest;

import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.TipoEventoHistorico;
import java.time.Instant;

public record EventoDeHistoricoResposta(TipoEventoHistorico tipo, String detalhe, Instant ocorridoEm) {

    static EventoDeHistoricoResposta de(EventoDeHistorico e) {
        return new EventoDeHistoricoResposta(e.tipo(), e.detalhe(), e.ocorridoEm());
    }
}
