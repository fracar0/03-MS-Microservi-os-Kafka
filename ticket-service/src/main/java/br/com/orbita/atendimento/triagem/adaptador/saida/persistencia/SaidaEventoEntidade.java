package br.com.orbita.atendimento.triagem.adaptador.saida.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Uma mensagem aguardando (ou já tendo recebido) a entrega ao Kafka. */
@Entity
@Table(name = "saida_evento")
public class SaidaEventoEntidade {

    private static final int LIMITE_DO_ERRO = 500;

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID chamadoId;

    @Column(nullable = false, length = 100)
    private String topico;

    @Column(nullable = false, length = 64)
    private String chave;

    @Column(nullable = false, length = 60)
    private String tipoEvento;

    @Column(nullable = false, length = 4000)
    private String corpo;

    @Column(nullable = false)
    private Instant criadoEm;

    private Instant publicadoEm;

    @Column(nullable = false)
    private int tentativas;

    @Column(length = LIMITE_DO_ERRO)
    private String ultimoErro;

    protected SaidaEventoEntidade() {
        // exigido pelo JPA
    }

    public static SaidaEventoEntidade nova(UUID id, UUID chamadoId, String topico, String chave,
                                           String tipoEvento, String corpo, Instant criadoEm) {
        SaidaEventoEntidade e = new SaidaEventoEntidade();
        e.id = id;
        e.chamadoId = chamadoId;
        e.topico = topico;
        e.chave = chave;
        e.tipoEvento = tipoEvento;
        e.corpo = corpo;
        e.criadoEm = criadoEm;
        e.tentativas = 0;
        return e;
    }

    public void marcarPublicado(Instant quando) {
        this.publicadoEm = quando;
        this.tentativas++;
        this.ultimoErro = null;
    }

    public void registrarFalha(String erro) {
        this.tentativas++;
        if (erro == null) {
            this.ultimoErro = "erro desconhecido";
        } else {
            this.ultimoErro = erro.length() > LIMITE_DO_ERRO ? erro.substring(0, LIMITE_DO_ERRO) : erro;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getChamadoId() {
        return chamadoId;
    }

    public String getTopico() {
        return topico;
    }

    public String getChave() {
        return chave;
    }

    public String getTipoEvento() {
        return tipoEvento;
    }

    public String getCorpo() {
        return corpo;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getPublicadoEm() {
        return publicadoEm;
    }

    public int getTentativas() {
        return tentativas;
    }

    public String getUltimoErro() {
        return ultimoErro;
    }
}
