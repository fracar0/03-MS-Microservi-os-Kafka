package br.com.orbita.atendimento.tecnico.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Chamado técnico como o technical-service o enxerga.
 *
 * Nasce com apenas id, nomeCliente e descricao (vindos da mensagem do Kafka).
 * Os demais campos ficam vazios até o primeiro PUT preencher o diagnóstico.
 */
@Entity
@Table(name = "chamado_tecnico")
public class ChamadoTecnico {

    @Id
    private UUID id;

    @Column(nullable = false, length = 120)
    private String nomeCliente;

    @Column(nullable = false, length = 1000)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 10)
    private TipoConexao tipoConexao;

    private Integer velocidadeContratada;

    private Integer velocidadeInformada;

    private Boolean possuiSinal;

    @Column(length = 200)
    private String enderecoInstalacao;

    private Boolean necessitaVisita;

    @Column(nullable = false)
    private Instant recebidoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    /** Controle de concorrência otimista, dois PUTs simultâneos não se sobrescrevem em silêncio. */
    @Version
    private Long versao;

    protected ChamadoTecnico() {
        // exigido pelo JPA
    }

    /** Chamado recém chegado do Kafka, ainda sem diagnóstico. */
    public static ChamadoTecnico recebido(UUID id, String nomeCliente, String descricao, Instant agora) {
        ChamadoTecnico c = new ChamadoTecnico();
        c.id = id;
        c.nomeCliente = nomeCliente;
        c.descricao = descricao;
        c.recebidoEm = agora;
        c.atualizadoEm = agora;
        return c;
    }

    /** Preenche (ou substitui) o diagnóstico técnico informado no PUT. */
    public void registrarDiagnostico(TipoConexao tipoConexao, Integer velocidadeContratada,
                                     Integer velocidadeInformada, Boolean possuiSinal,
                                     String enderecoInstalacao, Boolean necessitaVisita, Instant agora) {
        this.tipoConexao = tipoConexao;
        this.velocidadeContratada = velocidadeContratada;
        this.velocidadeInformada = velocidadeInformada;
        this.possuiSinal = possuiSinal;
        this.enderecoInstalacao = enderecoInstalacao;
        this.necessitaVisita = necessitaVisita;
        this.atualizadoEm = agora;
    }

    public UUID getId() {
        return id;
    }

    public String getNomeCliente() {
        return nomeCliente;
    }

    public String getDescricao() {
        return descricao;
    }

    public TipoConexao getTipoConexao() {
        return tipoConexao;
    }

    public Integer getVelocidadeContratada() {
        return velocidadeContratada;
    }

    public Integer getVelocidadeInformada() {
        return velocidadeInformada;
    }

    public Boolean getPossuiSinal() {
        return possuiSinal;
    }

    public String getEnderecoInstalacao() {
        return enderecoInstalacao;
    }

    public Boolean getNecessitaVisita() {
        return necessitaVisita;
    }

    public Instant getRecebidoEm() {
        return recebidoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public Long getVersao() {
        return versao;
    }
}
