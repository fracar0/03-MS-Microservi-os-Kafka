package br.com.orbita.atendimento.triagem.adaptador.saida.mensageria;

import java.time.Instant;
import java.util.UUID;

/**
 * Contrato da mensagem publicada no Kafka. O que trafega é este JSON, e não uma classe Java,
 * por isso cada consumidor tem a sua própria cópia do contrato.
 *
 * Exemplo:
 * {
 *   "eventId": "6f1c...", "tipo": "CHAMADO_ENCAMINHADO", "versao": 1,
 *   "ocorridoEm": "2026-12-06T15:00:00Z", "origem": "ticket-service",
 *   "payload": { "id": "a9d0...", "nomeCliente": "Marina Alves", "descricao": "Sem sinal desde ontem" }
 * }
 */
public record EnvelopeDeEvento(UUID eventId, String tipo, int versao, Instant ocorridoEm,
                               String origem, PayloadDoChamado payload) {

    public static final String TIPO_CHAMADO_ENCAMINHADO = "CHAMADO_ENCAMINHADO";
    public static final int VERSAO_ATUAL = 1;
    public static final String ORIGEM = "ticket-service";

    /** Exatamente o que o enunciado pede para a fila, id, nome do cliente e descrição do problema. */
    public record PayloadDoChamado(UUID id, String nomeCliente, String descricao) {
    }
}
