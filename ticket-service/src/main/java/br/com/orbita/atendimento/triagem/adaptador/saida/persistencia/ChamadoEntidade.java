package br.com.orbita.atendimento.triagem.adaptador.saida.persistencia;

import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import br.com.orbita.atendimento.triagem.dominio.StatusChamado;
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

/** Forma como o chamado é guardado. Fica isolada no adaptador, o domínio nunca a enxerga. */
@Entity
@Table(name = "chamado")
class ChamadoEntidade {

    @Id
    private UUID id;

    @Column(nullable = false, length = 120)
    private String nomeCliente;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, length = 20)
    private String telefone;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private CategoriaChamado categoria;

    @Column(nullable = false, length = 1000)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private StatusChamado status;

    @Column(nullable = false)
    private Instant dataAbertura;

    protected ChamadoEntidade() {
        // exigido pelo JPA
    }

    static ChamadoEntidade de(Chamado chamado) {
        ChamadoEntidade e = new ChamadoEntidade();
        e.id = chamado.id();
        e.nomeCliente = chamado.nomeCliente();
        e.email = chamado.email();
        e.telefone = chamado.telefone().valor();
        e.categoria = chamado.categoria();
        e.descricao = chamado.descricao();
        e.status = chamado.status();
        e.dataAbertura = chamado.dataAbertura();
        return e;
    }

    Chamado paraDominio() {
        return Chamado.reconstituir(id, nomeCliente, email, telefone, categoria, descricao, status, dataAbertura);
    }
}
