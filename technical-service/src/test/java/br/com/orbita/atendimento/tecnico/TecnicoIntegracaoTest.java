package br.com.orbita.atendimento.tecnico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.orbita.atendimento.tecnico.mensageria.CodecDeEnvelope;
import br.com.orbita.atendimento.tecnico.mensageria.EnvelopeDeEvento;
import br.com.orbita.atendimento.tecnico.repositorio.ChamadoTecnicoRepositorio;
import br.com.orbita.atendimento.tecnico.repositorio.EventoProcessadoRepositorio;
import br.com.orbita.atendimento.tecnico.servico.IngestaoDeChamadoTecnico;
import br.com.orbita.atendimento.tecnico.servico.ResultadoDaIngestao;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Teste do serviço inteiro: broker Kafka embutido, H2 em memória, Flyway e HTTP via MockMvc.
 * As mensagens são publicadas no tópico de verdade, e o consumidor real do serviço as processa.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 3)
class TecnicoIntegracaoTest {

    private static final String TOPICO = "chamado-tecnico";
    private static final String TOPICO_DLT = "chamado-tecnico.dlt";
    private static final Duration LIMITE = Duration.ofSeconds(20);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @Autowired
    private EmbeddedKafkaBroker broker;

    @Autowired
    private ChamadoTecnicoRepositorio chamados;

    @Autowired
    private EventoProcessadoRepositorio eventosProcessados;

    @Autowired
    private IngestaoDeChamadoTecnico ingestao;

    /** Espião do componente que lê o JSON, usado para simular falhas passageiras no consumo. */
    @MockitoSpyBean
    private CodecDeEnvelope codec;

    // ---------------------------------------------------------------- auxiliares

    private static String envelope(UUID eventId, UUID chamadoId, String nome, String descricao) {
        return """
                {"eventId":"%s","tipo":"CHAMADO_ENCAMINHADO","versao":1,"ocorridoEm":"2026-03-10T12:00:00Z",\
                "origem":"ticket-service","payload":{"id":"%s","nomeCliente":"%s","descricao":"%s"}}"""
                .formatted(eventId, chamadoId, nome, descricao);
    }

    private void publicar(String chave, String valor) throws Exception {
        kafka.send(TOPICO, chave, valor).get(10, TimeUnit.SECONDS);
    }

    private void aguardarChamado(UUID id) {
        await().atMost(LIMITE).untilAsserted(() ->
                mvc.perform(get("/api/chamados/tecnico/{id}", id)).andExpect(status().isOk()));
    }

    private UUID receberChamado(String nome, String descricao) throws Exception {
        UUID id = UUID.randomUUID();
        publicar(id.toString(), envelope(UUID.randomUUID(), id, nome, descricao));
        aguardarChamado(id);
        return id;
    }

    private Consumer<String, String> consumidorDaDlt() {
        Map<String, Object> props = KafkaTestUtils.consumerProps(UUID.randomUUID().toString(), "false", broker);
        props.put("auto.offset.reset", "earliest");
        var consumidor = new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer());
        consumidor.subscribe(java.util.List.of(TOPICO_DLT));
        return consumidor;
    }

    private ConsumerRecord<String, String> aguardarNaDlt(String chave) {
        try (Consumer<String, String> consumidor = consumidorDaDlt()) {
            AtomicReference<ConsumerRecord<String, String>> achado = new AtomicReference<>();
            await().atMost(LIMITE).until(() -> {
                for (ConsumerRecord<String, String> r : consumidor.poll(Duration.ofMillis(200))) {
                    if (chave.equals(r.key())) {
                        achado.set(r);
                    }
                }
                return achado.get() != null;
            });
            return achado.get();
        }
    }

    private boolean apareceNaDltEm(String chave, Duration janela) {
        try (Consumer<String, String> consumidor = consumidorDaDlt()) {
            long fim = System.nanoTime() + janela.toNanos();
            while (System.nanoTime() < fim) {
                for (ConsumerRecord<String, String> r : consumidor.poll(Duration.ofMillis(200))) {
                    if (chave.equals(r.key())) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    private static String cabecalho(ConsumerRecord<String, String> registro, String nome) {
        Header h = registro.headers().lastHeader(nome);
        return h == null ? null : new String(h.value(), StandardCharsets.UTF_8);
    }

    private static final String DIAGNOSTICO_SAUDAVEL = """
            {"tipoConexao":"FIBRA","velocidadeContratada":500,"velocidadeInformada":480,\
            "possuiSinal":true,"enderecoInstalacao":"Rua das Acácias, 120"}""";

    // ---------------------------------------------------------------- consumo

    @Test
    void mensagemDoKafkaViraChamadoSoComOsTresCamposIniciais() throws Exception {
        UUID id = receberChamado("Marina Alves", "Sem sinal desde ontem à noite.");

        mvc.perform(get("/api/chamados/tecnico/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.nomeCliente").value("Marina Alves"))
                .andExpect(jsonPath("$.descricao").value("Sem sinal desde ontem à noite."))
                .andExpect(jsonPath("$.tipoConexao").doesNotExist())
                .andExpect(jsonPath("$.velocidadeContratada").doesNotExist())
                .andExpect(jsonPath("$.velocidadeInformada").doesNotExist())
                .andExpect(jsonPath("$.possuiSinal").doesNotExist())
                .andExpect(jsonPath("$.enderecoInstalacao").doesNotExist())
                .andExpect(jsonPath("$.necessitaVisita").doesNotExist());
    }

    @Test
    void ingestaoDoMesmoEventoDuasVezesNaoDuplicaNada() {
        UUID eventId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        var evento = new EnvelopeDeEvento(eventId, EnvelopeDeEvento.TIPO_ESPERADO, 1, Instant.now(), "ticket-service",
                new EnvelopeDeEvento.PayloadDoChamado(id, "Caio Lima", "Internet lenta."));
        long antes = chamados.count();

        assertThat(ingestao.ingerir(evento)).isEqualTo(ResultadoDaIngestao.CRIADO);
        assertThat(ingestao.ingerir(evento)).isEqualTo(ResultadoDaIngestao.EVENTO_DUPLICADO);

        assertThat(chamados.count()).isEqualTo(antes + 1);
        assertThat(eventosProcessados.existsById(eventId)).isTrue();
    }

    @Test
    void eventoNovoParaChamadoExistenteNaoDesfazOQueOPutGravou() throws Exception {
        UUID id = receberChamado("Rita Souza", "Queda constante.");
        mvc.perform(put("/api/chamados/tecnico/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(DIAGNOSTICO_SAUDAVEL))
                .andExpect(status().isOk());

        // reenvio com outro eventId e texto diferente, como faria um relay que repete o chamado
        publicar(id.toString(), envelope(UUID.randomUUID(), id, "Outro Nome", "Texto diferente."));
        // mensagem sentinela na mesma chave, ordenada depois da anterior na mesma partição
        UUID sentinela = UUID.randomUUID();
        publicar(id.toString(), envelope(UUID.randomUUID(), sentinela, "Sentinela", "Marca o fim do processamento."));
        aguardarChamado(sentinela);

        mvc.perform(get("/api/chamados/tecnico/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeCliente").value("Rita Souza"))
                .andExpect(jsonPath("$.descricao").value("Queda constante."))
                .andExpect(jsonPath("$.tipoConexao").value("FIBRA"))
                .andExpect(jsonPath("$.velocidadeContratada").value(500));
    }

    // ---------------------------------------------------------------- falhas no consumo

    @Test
    void mensagemQueNaoEhJsonVaiDireitoParaADltSemRetentativas() throws Exception {
        String chave = UUID.randomUUID().toString();
        publicar(chave, "isto não é um json");

        ConsumerRecord<String, String> morta = aguardarNaDlt(chave);

        assertThat(morta.value()).isEqualTo("isto não é um json");
        assertThat(cabecalho(morta, KafkaHeaders.DLT_ORIGINAL_TOPIC)).isEqualTo(TOPICO);
        // o Spring embrulha a falha do ouvinte, e a exceção original fica no cabeçalho da causa
        assertThat(cabecalho(morta, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN)).contains("EnvelopeInvalidoException");
        // falha de contrato é definitiva, então o JSON só foi lido uma vez
        verify(codec, times(1)).ler("isto não é um json");
    }

    @Test
    void envelopeComTipoDesconhecidoVaiParaADlt() throws Exception {
        UUID id = UUID.randomUUID();
        String estranho = envelope(UUID.randomUUID(), id, "Ana", "Teste.").replace("CHAMADO_ENCAMINHADO", "OUTRA_COISA");
        publicar(id.toString(), estranho);

        ConsumerRecord<String, String> morta = aguardarNaDlt(id.toString());

        assertThat(cabecalho(morta, KafkaHeaders.DLT_EXCEPTION_MESSAGE)).contains("OUTRA_COISA");
        assertThat(chamados.existsById(id)).isFalse();
    }

    @Test
    void falhaPassageiraEhRetentadaEOChamadoAcabaSalvo() throws Exception {
        UUID id = UUID.randomUUID();
        doThrow(new IllegalStateException("falha simulada 1"))
                .doThrow(new IllegalStateException("falha simulada 2"))
                .doCallRealMethod()
                .when(codec).ler(contains(id.toString()));

        publicar(id.toString(), envelope(UUID.randomUUID(), id, "Bruno Reis", "Oscila à noite."));
        aguardarChamado(id);

        verify(codec, times(3)).ler(contains(id.toString()));
        assertThat(apareceNaDltEm(id.toString(), Duration.ofSeconds(2))).isFalse();
    }

    @Test
    void depoisDeEsgotarAsRetentativasAMensagemVaiParaADlt() throws Exception {
        UUID id = UUID.randomUUID();
        doThrow(new IllegalStateException("banco fora do ar"))
                .when(codec).ler(contains(id.toString()));

        publicar(id.toString(), envelope(UUID.randomUUID(), id, "Carla Dias", "Sem conexão."));

        ConsumerRecord<String, String> morta = aguardarNaDlt(id.toString());

        // 1 tentativa original + 3 retentativas configuradas
        verify(codec, times(4)).ler(contains(id.toString()));
        assertThat(cabecalho(morta, KafkaHeaders.DLT_EXCEPTION_MESSAGE)).contains("banco fora do ar");
        assertThat(morta.value()).contains(id.toString());
        assertThat(chamados.existsById(id)).isFalse();
    }

    // ---------------------------------------------------------------- API REST

    @Test
    void putPreencheODiagnosticoEOGetDevolveOMesmoResultado() throws Exception {
        UUID id = receberChamado("Davi Nunes", "Velocidade abaixo do contratado.");

        mvc.perform(put("/api/chamados/tecnico/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(DIAGNOSTICO_SAUDAVEL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoConexao").value("FIBRA"))
                .andExpect(jsonPath("$.velocidadeContratada").value(500))
                .andExpect(jsonPath("$.velocidadeInformada").value(480))
                .andExpect(jsonPath("$.possuiSinal").value(true))
                .andExpect(jsonPath("$.enderecoInstalacao").value("Rua das Acácias, 120"))
                .andExpect(jsonPath("$.necessitaVisita").value(false))
                .andExpect(jsonPath("$.nomeCliente").value("Davi Nunes"));

        mvc.perform(get("/api/chamados/tecnico/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoConexao").value("FIBRA"))
                .andExpect(jsonPath("$.necessitaVisita").value(false));
    }

    @Test
    void putSemSinalCalculaAVisitaTecnica() throws Exception {
        UUID id = receberChamado("Elisa Prado", "Luz do modem apagada.");

        mvc.perform(put("/api/chamados/tecnico/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoConexao":"RADIO","velocidadeContratada":100,"velocidadeInformada":0,
                                 "possuiSinal":false,"enderecoInstalacao":"Sítio Boa Vista, km 7"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.necessitaVisita").value(true));
    }

    @Test
    void putComCamposObrigatoriosAusentesDevolve400ComAListaDeViolacoes() throws Exception {
        UUID id = receberChamado("Fábio Melo", "Teste de validação.");

        String resposta = mvc.perform(put("/api/chamados/tecnico/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("VALIDACAO_FALHOU"))
                .andExpect(jsonPath("$.caminho").value("/api/chamados/tecnico/" + id))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode violacoes = json.readTree(resposta).get("violacoes");
        assertThat(violacoes).extracting(v -> v.get("campo").asText())
                .containsExactlyInAnyOrder("tipoConexao", "velocidadeContratada", "velocidadeInformada", "possuiSinal");
    }

    @Test
    void putComTipoDeConexaoInexistenteDevolve400EmUmaMensagemUtil() throws Exception {
        UUID id = receberChamado("Gina Torres", "Teste de enum.");

        mvc.perform(put("/api/chamados/tecnico/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoConexao":"SATELITE","velocidadeContratada":100,"velocidadeInformada":90,"possuiSinal":true}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_ILEGIVEL"))
                .andExpect(jsonPath("$.violacoes[0].campo").value("tipoConexao"))
                .andExpect(jsonPath("$.violacoes[0].problema").value(org.hamcrest.Matchers.containsString("FIBRA")));
    }

    @Test
    void putComDiagnosticoIncoerenteDevolve400ComCodigoProprio() throws Exception {
        UUID id = receberChamado("Hugo Pires", "Teste de regra.");

        mvc.perform(put("/api/chamados/tecnico/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoConexao":"CABO","velocidadeContratada":300,"velocidadeInformada":20,"possuiSinal":true}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DIAGNOSTICO_INCONSISTENTE"))
                .andExpect(jsonPath("$.violacoes[0].campo").value("enderecoInstalacao"));
    }

    @Test
    void putComJsonQuebradoDevolve400() throws Exception {
        UUID id = receberChamado("Iara Campos", "Teste de JSON quebrado.");

        mvc.perform(put("/api/chamados/tecnico/{id}", id).contentType(MediaType.APPLICATION_JSON).content("{ não é json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_ILEGIVEL"));
    }

    @Test
    void putEmChamadoInexistenteDevolve404() throws Exception {
        mvc.perform(put("/api/chamados/tecnico/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content(DIAGNOSTICO_SAUDAVEL))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CHAMADO_TECNICO_NAO_ENCONTRADO"));
    }

    @Test
    void getEmChamadoInexistenteDevolve404() throws Exception {
        mvc.perform(get("/api/chamados/tecnico/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.codigo").value("CHAMADO_TECNICO_NAO_ENCONTRADO"));
    }

    @Test
    void getComIdQueNaoEhUuidDevolve400() throws Exception {
        mvc.perform(get("/api/chamados/tecnico/{id}", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void listagemPodeSerFiltradaPorNecessidadeDeVisita() throws Exception {
        UUID comVisita = receberChamado("Joana Vaz", "Sem sinal.");
        UUID semVisita = receberChamado("Kleber Dutra", "Tudo certo.");
        mvc.perform(put("/api/chamados/tecnico/{id}", comVisita).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoConexao":"FIBRA","velocidadeContratada":200,"velocidadeInformada":0,
                                 "possuiSinal":false,"enderecoInstalacao":"Av. Central, 10"}"""))
                .andExpect(status().isOk());
        mvc.perform(put("/api/chamados/tecnico/{id}", semVisita).contentType(MediaType.APPLICATION_JSON)
                        .content(DIAGNOSTICO_SAUDAVEL))
                .andExpect(status().isOk());

        String filtrada = mvc.perform(get("/api/chamados/tecnico").param("necessitaVisita", "true"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String completa = mvc.perform(get("/api/chamados/tecnico"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(filtrada).contains(comVisita.toString()).doesNotContain(semVisita.toString());
        assertThat(completa).contains(comVisita.toString()).contains(semVisita.toString());
    }
}
