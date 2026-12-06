package br.com.orbita.atendimento.triagem.dominio;

import java.time.Instant;
import java.util.UUID;

/** Uma linha da linha do tempo de um chamado. */
public record EventoDeHistorico(UUID id, UUID chamadoId, TipoEventoHistorico tipo, String detalhe, Instant ocorridoEm) {

    public static EventoDeHistorico novo(UUID chamadoId, TipoEventoHistorico tipo, String detalhe, Instant ocorridoEm) {
        return new EventoDeHistorico(UUID.randomUUID(), chamadoId, tipo, detalhe, ocorridoEm);
    }
}
