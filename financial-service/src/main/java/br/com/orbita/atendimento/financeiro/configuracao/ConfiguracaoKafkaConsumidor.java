package br.com.orbita.atendimento.financeiro.configuracao;

import br.com.orbita.atendimento.financeiro.excecao.EnvelopeInvalidoException;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

/**
 * Kafka do consumidor, com tudo declarado de forma explícita:
 * deserializadores de texto, commit por registro, retry com backoff e dead letter topic.
 */
@Configuration
class ConfiguracaoKafkaConsumidor {

    @Bean
    ConsumerFactory<String, String> fabricaDeConsumidores(KafkaProperties propriedadesDoKafka) {
        Map<String, Object> configuracao = new HashMap<>(propriedadesDoKafka.buildConsumerProperties(null));
        configuracao.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        configuracao.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        configuracao.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        return new DefaultKafkaConsumerFactory<>(configuracao);
    }

    /** Produtor usado apenas para publicar as mensagens mortas. */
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

    /**
     * Política de falhas do consumidor.
     *
     * 1. Falha comum (banco fora do ar, por exemplo) leva retentativas com espera crescente.
     * 2. Esgotadas as retentativas, a mensagem vai para o tópico "chamado-financeiro.dlt" e o consumo segue.
     * 3. Falha de contrato (EnvelopeInvalidoException) não adianta repetir, vai direto para a DLT.
     */
    @Bean
    DefaultErrorHandler tratadorDeErrosDoConsumidor(KafkaTemplate<String, String> modeloDeEnvio,
                                                    PropriedadesFinanceiro propriedades) {
        var recuperador = new DeadLetterPublishingRecoverer(modeloDeEnvio,
                // partição negativa deixa o produtor escolher, e a DLT não precisa ter as mesmas partições
                (registro, erro) -> new TopicPartition(propriedades.topicoDeMensagensMortas(), -1));

        var r = propriedades.retentativas();
        var espera = new ExponentialBackOffWithMaxRetries(r.maximo());
        espera.setInitialInterval(r.intervaloInicialMs());
        espera.setMultiplier(r.multiplicador());
        espera.setMaxInterval(r.intervaloMaximoMs());

        var tratador = new DefaultErrorHandler(recuperador, espera);
        tratador.addNotRetryableExceptions(EnvelopeInvalidoException.class);
        return tratador;
    }

    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
            ConsumerFactory<String, String> fabrica, DefaultErrorHandler tratadorDeErros) {
        var container = new ConcurrentKafkaListenerContainerFactory<String, String>();
        container.setConsumerFactory(fabrica);
        container.setCommonErrorHandler(tratadorDeErros);
        container.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return container;
    }

    @Bean
    NewTopic topicoDeEntrada(PropriedadesFinanceiro propriedades) {
        return TopicBuilder.name(propriedades.topicoEntrada())
                .partitions(propriedades.particoes()).replicas(propriedades.fatorDeReplicacao()).build();
    }

    @Bean
    NewTopic topicoDeMensagensMortas(PropriedadesFinanceiro propriedades) {
        return TopicBuilder.name(propriedades.topicoDeMensagensMortas())
                .partitions(1).replicas(propriedades.fatorDeReplicacao()).build();
    }
}
