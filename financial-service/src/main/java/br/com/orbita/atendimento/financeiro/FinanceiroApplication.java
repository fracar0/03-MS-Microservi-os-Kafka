package br.com.orbita.atendimento.financeiro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * MS3 | Atendimento Financeiro (financial-service).
 * Consome o tópico chamado-financeiro e guarda os chamados no banco próprio.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class FinanceiroApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinanceiroApplication.class, args);
    }
}
