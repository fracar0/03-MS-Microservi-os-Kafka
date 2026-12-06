package br.com.orbita.atendimento.configuracao;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Ponto de partida do servidor de configuração (MS4).
 * Ele entrega a cada serviço a porta, o acesso ao Kafka e o acesso ao seu H2.
 */
@EnableConfigServer
@SpringBootApplication
public class ServidorDeConfiguracaoApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServidorDeConfiguracaoApplication.class, args);
    }
}
