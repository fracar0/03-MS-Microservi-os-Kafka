package br.com.orbita.atendimento.triagem.dominio;

/** Marcos da vida de um chamado, na ordem em que normalmente acontecem. */
public enum TipoEventoHistorico {
    /** O chamado foi recebido e gravado. */
    ABERTO,
    /** A mensagem do chamado foi entregue ao Kafka (confirmada pelo broker). */
    ENCAMINHADO,
    /** O atendimento foi encerrado. */
    FECHADO
}
