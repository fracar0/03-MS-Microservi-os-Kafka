package br.com.orbita.atendimento.tecnico.mensageria;

import br.com.orbita.atendimento.tecnico.servico.IngestaoDeChamadoTecnico;
import br.com.orbita.atendimento.tecnico.servico.ResultadoDaIngestao;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Ouve o tópico chamado-tecnico. O método não captura exceções de propósito,
 * quem decide entre retentar e enviar à DLT é o DefaultErrorHandler configurado no container.
 */
@Component
class OuvinteDeChamadoTecnico {

    private static final Logger log = LoggerFactory.getLogger(OuvinteDeChamadoTecnico.class);

    private final CodecDeEnvelope codec;
    private final IngestaoDeChamadoTecnico ingestao;

    OuvinteDeChamadoTecnico(CodecDeEnvelope codec, IngestaoDeChamadoTecnico ingestao) {
        this.codec = codec;
        this.ingestao = ingestao;
    }

    @KafkaListener(topics = "${orbita.tecnico.topico-entrada:chamado-tecnico}",
            groupId = "${spring.kafka.consumer.group-id}")
    void aoReceber(ConsumerRecord<String, String> registro) {
        EnvelopeDeEvento envelope = codec.ler(registro.value());
        ResultadoDaIngestao resultado = ingestao.ingerir(envelope);

        log.info("Chamado técnico {} (partição {}, offset {}): {}",
                envelope.payload().id(), registro.partition(), registro.offset(), resultado);
    }
}
