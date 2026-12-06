package br.com.orbita.atendimento.financeiro.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Chamado financeiro como o financial-service o enxerga.
 *
 * Nasce com apenas id, nomeCliente e descricao (vindos da mensagem do Kafka).
 * Os dados da fatura ficam vazios até o primeiro PUT preenchê-los.
 */
@Entity
@Table(name = "chamado_financeiro")
public class ChamadoFinanceiro {

    @Id
    private UUID id;

    @Column(nullable = false, length = 120)
    private String nomeCliente;

    @Column(nullable = false, length = 1000)
    private String descricao;

    @Column(length = 30)
    private String numeroFatura;

    @Column(precision = 12, scale = 2)
    private BigDecimal valorFatura;

    private LocalDate dataVencimento;

    private LocalDate dataPagamento;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 10)
    private FormaPagamento formaPagamento;

    @Column(nullable = false)
    private Instant recebidoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    /** Controle de concorrência otimista, dois PUTs simultâneos não se sobrescrevem em silêncio. */
    @Version
    private Long versao;

    protected ChamadoFinanceiro() {
        // exigido pelo JPA
    }

    /** Chamado recém chegado do Kafka, ainda sem dados de fatura. */
    public static ChamadoFinanceiro recebido(UUID id, String nomeCliente, String descricao, Instant agora) {
        ChamadoFinanceiro c = new ChamadoFinanceiro();
        c.id = id;
        c.nomeCliente = nomeCliente;
        c.descricao = descricao;
        c.recebidoEm = agora;
        c.atualizadoEm = agora;
        return c;
    }

    /** Preenche (ou substitui) os dados da fatura informados no PUT. */
    public void registrarFatura(String numeroFatura, BigDecimal valorFatura, LocalDate dataVencimento,
                                LocalDate dataPagamento, FormaPagamento formaPagamento, Instant agora) {
        this.numeroFatura = numeroFatura;
        this.valorFatura = valorFatura;
        this.dataVencimento = dataVencimento;
        this.dataPagamento = dataPagamento;
        this.formaPagamento = formaPagamento;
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

    public String getNumeroFatura() {
        return numeroFatura;
    }

    public BigDecimal getValorFatura() {
        return valorFatura;
    }

    public LocalDate getDataVencimento() {
        return dataVencimento;
    }

    public LocalDate getDataPagamento() {
        return dataPagamento;
    }

    public FormaPagamento getFormaPagamento() {
        return formaPagamento;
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
