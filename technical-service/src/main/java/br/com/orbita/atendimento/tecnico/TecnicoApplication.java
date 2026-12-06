package br.com.orbita.atendimento.tecnico;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * MS2 | Atendimento Técnico (technical-service).
 * Consome o tópico chamado-tecnico e guarda os chamados no banco próprio.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class TecnicoApplication {

    public static void main(String[] args) {
        SpringApplication.run(TecnicoApplication.class, args);
    }
}
