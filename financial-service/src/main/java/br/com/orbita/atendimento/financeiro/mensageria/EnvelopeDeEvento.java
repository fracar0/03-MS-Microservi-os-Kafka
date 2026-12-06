package br.com.orbita.atendimento.financeiro.mensageria;

import java.time.Instant;
import java.util.UUID;

/**
 * Visão do consumidor sobre o contrato da mensagem. Esta classe é uma CÓPIA PRÓPRIA do
 * contrato, e não código compartilhado com o ticket-service. O que une os dois serviços é
 * somente o formato JSON.
 */
public record EnvelopeDeEvento(UUID eventId, String tipo, Integer versao, Instant ocorridoEm,
                               String origem, PayloadDoChamado payload) {

    public static final String TIPO_ESPERADO = "CHAMADO_ENCAMINHADO";
    public static final int VERSAO_SUPORTADA = 1;

    public record PayloadDoChamado(UUID id, String nomeCliente, String descricao) {
    }
}
