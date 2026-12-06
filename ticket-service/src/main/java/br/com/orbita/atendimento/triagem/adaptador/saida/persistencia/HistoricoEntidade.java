package br.com.orbita.atendimento.triagem.adaptador.saida.persistencia;

import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.TipoEventoHistorico;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "historico_chamado")
class HistoricoEntidade {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID chamadoId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private TipoEventoHistorico tipo;

    @Column(length = 300)
    private String detalhe;

    @Column(nullable = false)
    private Instant ocorridoEm;

    protected HistoricoEntidade() {
        // exigido pelo JPA
    }

    static HistoricoEntidade de(EventoDeHistorico evento) {
        HistoricoEntidade e = new HistoricoEntidade();
        e.id = evento.id();
        e.chamadoId = evento.chamadoId();
        e.tipo = evento.tipo();
        e.detalhe = evento.detalhe();
        e.ocorridoEm = evento.ocorridoEm();
        return e;
    }

    EventoDeHistorico paraDominio() {
        return new EventoDeHistorico(id, chamadoId, tipo, detalhe, ocorridoEm);
    }
}
