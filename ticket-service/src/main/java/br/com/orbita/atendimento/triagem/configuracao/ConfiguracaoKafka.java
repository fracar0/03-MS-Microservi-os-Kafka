package br.com.orbita.atendimento.triagem.configuracao;

import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

/**
 * Kafka do produtor, com os serializadores declarados de forma explícita.
 * Chave e valor são texto. O JSON do envelope é montado pelo CodecDeEnvelope.
 */
@Configuration
class ConfiguracaoKafka {

    @Bean
    ProducerFactory<String, String> fabricaDeProdutores(KafkaProperties propriedadesDoKafka) {
        Map<String, Object> configuracao = new HashMap<>(propriedadesDoKafka.buildProducerProperties(null));
        configuracao.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configuracao.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        return new DefaultKafkaProducerFactory<>(configuracao);
    }

    @Bean
    KafkaTemplate<String, String> modeloDeEnvio(ProducerFactory<String, String> fabrica) {
        return new KafkaTemplate<>(fabrica);
    }

    @Bean
    NewTopic topicoDeChamadosTecnicos(PropriedadesTriagem propriedades) {
        var t = propriedades.topicos();
        return TopicBuilder.name(t.tecnico()).partitions(t.particoes()).replicas(t.fatorDeReplicacao()).build();
    }

    @Bean
    NewTopic topicoDeChamadosFinanceiros(PropriedadesTriagem propriedades) {
        var t = propriedades.topicos();
        return TopicBuilder.name(t.financeiro()).partitions(t.particoes()).replicas(t.fatorDeReplicacao()).build();
    }
}
