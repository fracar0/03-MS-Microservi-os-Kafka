package br.com.orbita.atendimento.configuracao;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;

/**
 * Sobe o servidor de verdade e pede a configuração como um cliente faria.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EntregaDeConfiguracaoTest {

    @Autowired
    private TestRestTemplate http;

    /** Junta todas as fontes de propriedades na ordem de prioridade devolvida pelo servidor. */
    private Map<String, String> propriedadesDe(String servico) {
        JsonNode resposta = http.getForObject("/" + servico + "/default", JsonNode.class);
        assertThat(resposta).as("resposta do servidor para %s", servico).isNotNull();

        Map<String, String> resultado = new HashMap<>();
        // As fontes vêm da mais específica para a mais genérica, então percorremos ao contrário.
        JsonNode fontes = resposta.get("propertySources");
        for (int i = fontes.size() - 1; i >= 0; i--) {
            fontes.get(i).get("source").properties()
                    .forEach(entrada -> resultado.put(entrada.getKey(), entrada.getValue().asText()));
        }
        return resultado;
    }

    @ParameterizedTest(name = "{0} roda na porta {1} e usa o H2 {2}")
    @CsvSource({
            "ticket-service,9001,jdbc:h2:file:./dados/ticket-service;DB_CLOSE_ON_EXIT=FALSE",
            "technical-service,9002,jdbc:h2:file:./dados/technical-service;DB_CLOSE_ON_EXIT=FALSE",
            "financial-service,9003,jdbc:h2:file:./dados/financial-service;DB_CLOSE_ON_EXIT=FALSE"
    })
    void entregaPortaEBancoDeCadaServico(String servico, String porta, String urlDoBanco) {
        Map<String, String> props = propriedadesDe(servico);

        assertThat(props).containsEntry("server.port", porta);
        assertThat(props).containsEntry("spring.datasource.url", urlDoBanco);
    }

    @Test
    void todosOsServicosRecebemOEnderecoDoKafka() {
        for (String servico : new String[] {"ticket-service", "technical-service", "financial-service"}) {
            assertThat(propriedadesDe(servico))
                    .as("kafka de %s", servico)
                    .containsEntry("spring.kafka.bootstrap-servers", "localhost:9092");
        }
    }

    @Test
    void cadaConsumidorRecebeOSeuGrupoEOSeuTopico() {
        Map<String, String> tecnico = propriedadesDe("technical-service");
        assertThat(tecnico).containsEntry("spring.kafka.consumer.group-id", "technical-service");
        assertThat(tecnico).containsEntry("orbita.tecnico.topico-entrada", "chamado-tecnico");

        Map<String, String> financeiro = propriedadesDe("financial-service");
        assertThat(financeiro).containsEntry("spring.kafka.consumer.group-id", "financial-service");
        assertThat(financeiro).containsEntry("orbita.financeiro.topico-entrada", "chamado-financeiro");
    }

    @Test
    void oProdutorRecebeOsNomesDosTopicosDoEnunciado() {
        Map<String, String> ticket = propriedadesDe("ticket-service");
        assertThat(ticket).containsEntry("orbita.triagem.topicos.tecnico", "chamado-tecnico");
        assertThat(ticket).containsEntry("orbita.triagem.topicos.financeiro", "chamado-financeiro");
    }
}
