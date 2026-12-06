package br.com.orbita.atendimento.triagem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Teste de ponta a ponta DENTRO do serviço: HTTP de verdade (MockMvc), banco H2 de verdade
 * e um broker Kafka embutido. Um consumidor de teste confere o que chegou em cada tópico.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 3)
class TriagemIntegracaoTest {

    private static final String TOPICO_TECNICO = "chamado-tecnico";
    private static final String TOPICO_FINANCEIRO = "chamado-financeiro";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private EmbeddedKafkaBroker broker;

    private final List<Consumer<String, String>> consumidoresAbertos = new ArrayList<>();

    @AfterEach
    void fecharConsumidores() {
        consumidoresAbertos.forEach(Consumer::close);
        consumidoresAbertos.clear();
    }

    // ---------------------------------------------------------------- auxiliares

    private String corpoDeAbertura(String categoria) {
        return """
                {
                  "nomeCliente": "Marina Alves",
                  "email": "marina@exemplo.com",
                  "telefone": "(11) 91234-5678",
                  "categoria": "%s",
                  "descricao": "Sem sinal de internet desde ontem à noite."
                }
                """.formatted(categoria);
    }

    private UUID abrirChamado(String categoria) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/chamados")
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("UTF-8")
                        .content(corpoDeAbertura(categoria)))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(lerJson(resultado).get("id").asText());
    }

    private JsonNode lerJson(MvcResult resultado) throws Exception {
        return json.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Consumer<String, String> novoConsumidor(String topico) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "teste-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
        Consumer<String, String> consumidor =
                new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer());
        consumidor.subscribe(List.of(topico));
        consumidoresAbertos.add(consumidor);
        return consumidor;
    }

    /** Espera aparecer no tópico a mensagem cuja chave é o id do chamado. */
    private ConsumerRecord<String, String> esperarMensagem(String topico, UUID chamadoId) {
        Consumer<String, String> consumidor = novoConsumidor(topico);
        List<ConsumerRecord<String, String>> encontrados = new ArrayList<>();
        await().atMost(20, TimeUnit.SECONDS).pollInterval(Duration.ofMillis(200)).until(() -> {
            consumidor.poll(Duration.ofMillis(200)).forEach(r -> {
                if (chamadoId.toString().equals(r.key())) {
                    encontrados.add(r);
                }
            });
            return !encontrados.isEmpty();
        });
        return encontrados.get(0);
    }

    private boolean mensagemApareceEm(String topico, UUID chamadoId, Duration janela) {
        Consumer<String, String> consumidor = novoConsumidor(topico);
        long limite = System.nanoTime() + janela.toNanos();
        while (System.nanoTime() < limite) {
            for (ConsumerRecord<String, String> r : consumidor.poll(Duration.ofMillis(200))) {
                if (chamadoId.toString().equals(r.key())) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- triagem para o Kafka

    @Test
    void chamadoTecnicoVaiSomenteParaOTopicoTecnico() throws Exception {
        UUID id = abrirChamado("TECNICO");

        ConsumerRecord<String, String> registro = esperarMensagem(TOPICO_TECNICO, id);

        assertThat(registro.topic()).isEqualTo(TOPICO_TECNICO);
        assertThat(registro.key()).isEqualTo(id.toString());
        assertThat(new String(registro.headers().lastHeader("tipo-evento").value(), StandardCharsets.UTF_8))
                .isEqualTo("CHAMADO_ENCAMINHADO");
        assertThat(new String(registro.headers().lastHeader("correlation-id").value(), StandardCharsets.UTF_8))
                .isEqualTo(id.toString());

        JsonNode envelope = json.readTree(registro.value());
        assertThat(UUID.fromString(envelope.get("eventId").asText())).isNotNull();
        assertThat(envelope.get("tipo").asText()).isEqualTo("CHAMADO_ENCAMINHADO");
        assertThat(envelope.get("versao").asInt()).isEqualTo(1);
        assertThat(envelope.get("origem").asText()).isEqualTo("ticket-service");
        assertThat(envelope.get("ocorridoEm").asText()).endsWith("Z");

        JsonNode payload = envelope.get("payload");
        assertThat(payload.get("id").asText()).isEqualTo(id.toString());
        assertThat(payload.get("nomeCliente").asText()).isEqualTo("Marina Alves");
        assertThat(payload.get("descricao").asText()).isEqualTo("Sem sinal de internet desde ontem à noite.");
        // O enunciado pede só id, nome do cliente e descrição na mensagem.
        assertThat(payload.size()).isEqualTo(3);

        assertThat(mensagemApareceEm(TOPICO_FINANCEIRO, id, Duration.ofSeconds(1))).isFalse();
    }

    @Test
    void chamadoFinanceiroVaiSomenteParaOTopicoFinanceiro() throws Exception {
        UUID id = abrirChamado("FINANCEIRO");

        ConsumerRecord<String, String> registro = esperarMensagem(TOPICO_FINANCEIRO, id);

        assertThat(registro.topic()).isEqualTo(TOPICO_FINANCEIRO);
        assertThat(json.readTree(registro.value()).get("payload").get("id").asText()).isEqualTo(id.toString());
        assertThat(mensagemApareceEm(TOPICO_TECNICO, id, Duration.ofSeconds(1))).isFalse();
    }

    @Test
    void historicoMostraAbertoEDepoisEncaminhado() throws Exception {
        UUID id = abrirChamado("TECNICO");

        await().atMost(15, TimeUnit.SECONDS).pollInterval(Duration.ofMillis(200)).untilAsserted(() ->
                mvc.perform(get("/api/chamados/{id}/historico", id))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.length()").value(2))
                        .andExpect(jsonPath("$[0].tipo").value("ABERTO"))
                        .andExpect(jsonPath("$[1].tipo").value("ENCAMINHADO")));
    }

    // ---------------------------------------------------------------- endpoints do enunciado

    @Test
    void postDevolve201ComLocationEOsAtributosDoEnunciado() throws Exception {
        mvc.perform(post("/api/chamados")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeAbertura("TECNICO")))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.nomeCliente").value("Marina Alves"))
                .andExpect(jsonPath("$.email").value("marina@exemplo.com"))
                .andExpect(jsonPath("$.telefone").value("+5511912345678"))
                .andExpect(jsonPath("$.categoria").value("TECNICO"))
                .andExpect(jsonPath("$.status").value("ABERTO"))
                .andExpect(jsonPath("$.dataAbertura").exists());
    }

    @Test
    void getPorIdEListagemFuncionam() throws Exception {
        UUID id = abrirChamado("FINANCEIRO");

        mvc.perform(get("/api/chamados/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.categoria").value("FINANCEIRO"));

        mvc.perform(get("/api/chamados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + id + "')]").exists());
    }

    @Test
    void listagemAceitaFiltrosOpcionais() throws Exception {
        UUID tecnico = abrirChamado("TECNICO");
        UUID financeiro = abrirChamado("FINANCEIRO");
        mvc.perform(post("/api/chamados/{id}/fechamento", financeiro)).andExpect(status().isOk());

        mvc.perform(get("/api/chamados").param("categoria", "TECNICO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + tecnico + "')]").exists())
                .andExpect(jsonPath("$[?(@.id=='" + financeiro + "')]").doesNotExist());

        mvc.perform(get("/api/chamados").param("status", "FECHADO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + financeiro + "')]").exists())
                .andExpect(jsonPath("$[?(@.id=='" + tecnico + "')]").doesNotExist());

        mvc.perform(get("/api/chamados").param("categoria", "INEXISTENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    // ---------------------------------------------------------------- erros

    @Test
    void corpoVazioAcusaTodosOsCamposObrigatorios() throws Exception {
        mvc.perform(post("/api/chamados").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("VALIDACAO_FALHOU"))
                .andExpect(jsonPath("$.caminho").value("/api/chamados"))
                .andExpect(jsonPath("$.violacoes.length()").value(5));
    }

    @Test
    void telefoneInvalidoEhRecusadoComMensagemClara() throws Exception {
        String corpo = corpoDeAbertura("TECNICO").replace("(11) 91234-5678", "12345");

        mvc.perform(post("/api/chamados").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violacoes[0].campo").value("telefone"));
    }

    @Test
    void categoriaDesconhecidaDevolve400ListandoOsValoresAceitos() throws Exception {
        mvc.perform(post("/api/chamados").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeAbertura("COMERCIAL")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_ILEGIVEL"))
                .andExpect(jsonPath("$.violacoes[0].campo").value("categoria"))
                .andExpect(jsonPath("$.violacoes[0].problema").value(
                        org.hamcrest.Matchers.containsString("TECNICO, FINANCEIRO")));
    }

    @Test
    void jsonMalFormadoOuAusenteDevolve400() throws Exception {
        mvc.perform(post("/api/chamados").contentType(MediaType.APPLICATION_JSON).content("{nao e json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_ILEGIVEL"));

        mvc.perform(post("/api/chamados").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_ILEGIVEL"));
    }

    @Test
    void chamadoInexistenteDevolve404() throws Exception {
        UUID inexistente = UUID.randomUUID();

        mvc.perform(get("/api/chamados/{id}", inexistente))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CHAMADO_NAO_ENCONTRADO"));

        mvc.perform(get("/api/chamados/{id}/historico", inexistente))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/chamados/{id}/fechamento", inexistente))
                .andExpect(status().isNotFound());
    }

    @Test
    void idMalFormadoDevolve400() throws Exception {
        mvc.perform(get("/api/chamados/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void fecharDuasVezesDevolve409() throws Exception {
        UUID id = abrirChamado("TECNICO");

        mvc.perform(post("/api/chamados/{id}/fechamento", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Cliente confirmou que voltou\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FECHADO"));

        mvc.perform(post("/api/chamados/{id}/fechamento", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CHAMADO_JA_FECHADO"));

        await().atMost(15, TimeUnit.SECONDS).untilAsserted(() ->
                mvc.perform(get("/api/chamados/{id}/historico", id))
                        .andExpect(jsonPath("$.length()").value(3))
                        .andExpect(jsonPath("$[?(@.tipo=='FECHADO')].detalhe")
                                .value("Cliente confirmou que voltou")));
    }

    @Test
    void enderecoInexistenteDevolve404NoFormatoDeErroDaApi() throws Exception {
        mvc.perform(get("/api/nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_INEXISTENTE"));
    }
}
