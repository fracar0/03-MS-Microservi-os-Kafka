package br.com.orbita.atendimento.triagem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * MS1 | Atendimento e Triagem (ticket-service).
 * Recebe o chamado, grava no banco próprio e encaminha ao Kafka conforme a categoria.
 */
@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class TriagemApplication {

    public static void main(String[] args) {
        SpringApplication.run(TriagemApplication.class, args);
    }
}
