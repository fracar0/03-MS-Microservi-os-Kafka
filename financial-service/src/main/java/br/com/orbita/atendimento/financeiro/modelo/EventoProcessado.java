package br.com.orbita.atendimento.financeiro.modelo;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Marca um evento do Kafka como já aplicado. É a base da idempotência do consumidor. */
@Entity
@Table(name = "evento_processado")
public class EventoProcessado {

    @Id
    private UUID eventId;

    private Instant processadoEm;

    protected EventoProcessado() {
        // exigido pelo JPA
    }

    public EventoProcessado(UUID eventId, Instant processadoEm) {
        this.eventId = eventId;
        this.processadoEm = processadoEm;
    }

    public UUID getEventId() {
        return eventId;
    }

    public Instant getProcessadoEm() {
        return processadoEm;
    }
}
