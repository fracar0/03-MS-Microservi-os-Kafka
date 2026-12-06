package br.com.orbita.atendimento.triagem.configuracao;

import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propriedades "orbita.triagem.*", entregues pelo config-server.
 * Os valores padrão repetem os nomes definidos no enunciado.
 */
@ConfigurationProperties(prefix = "orbita.triagem")
public record PropriedadesTriagem(@DefaultValue Topicos topicos, @DefaultValue Outbox outbox) {

    public record Topicos(@DefaultValue("chamado-tecnico") String tecnico,
                          @DefaultValue("chamado-financeiro") String financeiro,
                          @DefaultValue("3") int particoes,
                          @DefaultValue("1") short fatorDeReplicacao) {

        /** A triagem em si: cada categoria tem o seu tópico. */
        public String paraCategoria(CategoriaChamado categoria) {
            return switch (categoria) {
                case TECNICO -> tecnico;
                case FINANCEIRO -> financeiro;
            };
        }
    }

    public record Outbox(@DefaultValue("500") long intervaloMs,
                         @DefaultValue("50") int tamanhoDoLote,
                         @DefaultValue("6000") long timeoutDeEnvioMs) {
    }
}
