package br.com.orbita.atendimento.tecnico.configuracao;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoGeral {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
