package br.com.orbita.atendimento.financeiro.excecao;

/**
 * A mensagem do Kafka não segue o contrato esperado. Repetir a leitura nunca vai resolver,
 * por isso o tratador de erros do consumidor envia esta falha direto para o tópico de mensagens mortas.
 */
public class EnvelopeInvalidoException extends RuntimeException {

    public EnvelopeInvalidoException(String motivo) {
        super(motivo);
    }

    public EnvelopeInvalidoException(String motivo, Throwable causa) {
        super(motivo, causa);
    }
}
