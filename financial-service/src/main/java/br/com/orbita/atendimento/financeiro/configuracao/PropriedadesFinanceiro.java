package br.com.orbita.atendimento.financeiro.configuracao;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Propriedades "orbita.financeiro.*", entregues pelo config-server. */
@ConfigurationProperties(prefix = "orbita.financeiro")
public record PropriedadesFinanceiro(@DefaultValue("chamado-financeiro") String topicoEntrada,
                                  @DefaultValue("3") int particoes,
                                  @DefaultValue("1") short fatorDeReplicacao,
                                  @DefaultValue Retentativas retentativas) {

    /** Tópico das mensagens que não puderam ser processadas (dead letter topic). */
    public String topicoDeMensagensMortas() {
        return topicoEntrada + ".dlt";
    }

    /** Quantas vezes tentar de novo e com que espaçamento (backoff exponencial). */
    public record Retentativas(@DefaultValue("3") int maximo,
                               @DefaultValue("500") long intervaloInicialMs,
                               @DefaultValue("2.0") double multiplicador,
                               @DefaultValue("4000") long intervaloMaximoMs) {
    }
}
