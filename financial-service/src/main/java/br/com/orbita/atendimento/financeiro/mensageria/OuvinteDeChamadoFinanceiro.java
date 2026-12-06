package br.com.orbita.atendimento.financeiro.mensageria;

import br.com.orbita.atendimento.financeiro.servico.IngestaoDeChamadoFinanceiro;
import br.com.orbita.atendimento.financeiro.servico.ResultadoDaIngestao;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Ouve o tópico chamado-financeiro. O método não captura exceções de propósito,
 * quem decide entre retentar e enviar à DLT é o DefaultErrorHandler configurado no container.
 */
@Component
class OuvinteDeChamadoFinanceiro {

    private static final Logger log = LoggerFactory.getLogger(OuvinteDeChamadoFinanceiro.class);

    private final CodecDeEnvelope codec;
    private final IngestaoDeChamadoFinanceiro ingestao;

    OuvinteDeChamadoFinanceiro(CodecDeEnvelope codec, IngestaoDeChamadoFinanceiro ingestao) {
        this.codec = codec;
        this.ingestao = ingestao;
    }

    @KafkaListener(topics = "${orbita.financeiro.topico-entrada:chamado-financeiro}",
            groupId = "${spring.kafka.consumer.group-id}")
    void aoReceber(ConsumerRecord<String, String> registro) {
        EnvelopeDeEvento envelope = codec.ler(registro.value());
        ResultadoDaIngestao resultado = ingestao.ingerir(envelope);

        log.info("Chamado financeiro {} (partição {}, offset {}): {}",
                envelope.payload().id(), registro.partition(), registro.offset(), resultado);
    }
}
