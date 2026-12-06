package br.com.orbita.atendimento.triagem.configuracao;

import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.AgendadorDeEncaminhamento;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeChamados;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeHistorico;
import br.com.orbita.atendimento.triagem.aplicacao.servico.ServicoDeTriagem;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Liga o núcleo da aplicação (sem Spring) aos adaptadores. */
@Configuration
class ConfiguracaoDaAplicacao {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    ServicoDeTriagem servicoDeTriagem(RepositorioDeChamados chamados, RepositorioDeHistorico historico,
                                      AgendadorDeEncaminhamento encaminhamento, Clock relogio) {
        return new ServicoDeTriagem(chamados, historico, encaminhamento, relogio);
    }
}
