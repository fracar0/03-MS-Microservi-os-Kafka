package br.com.orbita.atendimento.financeiro;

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

import br.com.orbita.atendimento.financeiro.mensageria.CodecDeEnvelope;
import br.com.orbita.atendimento.financeiro.mensageria.EnvelopeDeEvento;
import br.com.orbita.atendimento.financeiro.repositorio.ChamadoFinanceiroRepositorio;
import br.com.orbita.atendimento.financeiro.repositorio.EventoProcessadoRepositorio;
import br.com.orbita.atendimento.financeiro.servico.IngestaoDeChamadoFinanceiro;
import br.com.orbita.atendimento.financeiro.servico.ResultadoDaIngestao;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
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
class FinanceiroIntegracaoTest {

    private static final String TOPICO = "chamado-financeiro";
    private static final String TOPICO_DLT = "chamado-financeiro.dlt";
    private static final Duration LIMITE = Duration.ofSeconds(20);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @Autowired
    private EmbeddedKafkaBroker broker;

    @Autowired
    private ChamadoFinanceiroRepositorio chamados;

    @Autowired
    private EventoProcessadoRepositorio eventosProcessados;

    @Autowired
    private IngestaoDeChamadoFinanceiro ingestao;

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

    private static LocalDate hoje() {
        return LocalDate.now(FUSO);
    }

    private static String faturaEmAberto() {
        return """
                {"numeroFatura":"fat-2026-000123","valorFatura":129.90,"dataVencimento":"%s"}"""
                .formatted(hoje().plusDays(7));
    }

    private static String faturaPaga(String forma) {
        return """
                {"numeroFatura":"FAT-2026-000124","valorFatura":89.50,"dataVencimento":"%s",\
                "dataPagamento":"%s","formaPagamento":"%s"}"""
                .formatted(hoje().minusDays(3), hoje().minusDays(1), forma);
    }

    private void publicar(String chave, String valor) throws Exception {
        kafka.send(TOPICO, chave, valor).get(10, TimeUnit.SECONDS);
    }

    private void aguardarChamado(UUID id) {
        await().atMost(LIMITE).untilAsserted(() ->
                mvc.perform(get("/api/chamados/financeiro/{id}", id)).andExpect(status().isOk()));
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
        consumidor.subscribe(List.of(TOPICO_DLT));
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

    // ---------------------------------------------------------------- consumo

    @Test
    void mensagemDoKafkaViraChamadoSoComOsTresCamposIniciais() throws Exception {
        UUID id = receberChamado("Marina Alves", "Cobrança duplicada no cartão.");

        mvc.perform(get("/api/chamados/financeiro/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.nomeCliente").value("Marina Alves"))
                .andExpect(jsonPath("$.descricao").value("Cobrança duplicada no cartão."))
                .andExpect(jsonPath("$.numeroFatura").doesNotExist())
                .andExpect(jsonPath("$.valorFatura").doesNotExist())
                .andExpect(jsonPath("$.dataVencimento").doesNotExist())
                .andExpect(jsonPath("$.dataPagamento").doesNotExist())
                .andExpect(jsonPath("$.formaPagamento").doesNotExist());
    }

    @Test
    void ingestaoDoMesmoEventoDuasVezesNaoDuplicaNada() {
        UUID eventId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        var evento = new EnvelopeDeEvento(eventId, EnvelopeDeEvento.TIPO_ESPERADO, 1, Instant.now(), "ticket-service",
                new EnvelopeDeEvento.PayloadDoChamado(id, "Caio Lima", "Fatura com valor errado."));
        long antes = chamados.count();

        assertThat(ingestao.ingerir(evento)).isEqualTo(ResultadoDaIngestao.CRIADO);
        assertThat(ingestao.ingerir(evento)).isEqualTo(ResultadoDaIngestao.EVENTO_DUPLICADO);

        assertThat(chamados.count()).isEqualTo(antes + 1);
        assertThat(eventosProcessados.existsById(eventId)).isTrue();
    }

    @Test
    void eventoNovoParaChamadoExistenteNaoDesfazOQueOPutGravou() throws Exception {
        UUID id = receberChamado("Rita Souza", "Quero a segunda via do boleto.");
        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(faturaEmAberto()))
                .andExpect(status().isOk());

        publicar(id.toString(), envelope(UUID.randomUUID(), id, "Outro Nome", "Texto diferente."));
        // mensagem sentinela na mesma chave, ordenada depois da anterior na mesma partição
        UUID sentinela = UUID.randomUUID();
        publicar(id.toString(), envelope(UUID.randomUUID(), sentinela, "Sentinela", "Marca o fim do processamento."));
        aguardarChamado(sentinela);

        mvc.perform(get("/api/chamados/financeiro/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeCliente").value("Rita Souza"))
                .andExpect(jsonPath("$.descricao").value("Quero a segunda via do boleto."))
                .andExpect(jsonPath("$.numeroFatura").value("FAT-2026-000123"));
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

        publicar(id.toString(), envelope(UUID.randomUUID(), id, "Bruno Reis", "Juros indevidos."));
        aguardarChamado(id);

        verify(codec, times(3)).ler(contains(id.toString()));
        assertThat(apareceNaDltEm(id.toString(), Duration.ofSeconds(2))).isFalse();
    }

    @Test
    void depoisDeEsgotarAsRetentativasAMensagemVaiParaADlt() throws Exception {
        UUID id = UUID.randomUUID();
        doThrow(new IllegalStateException("banco fora do ar"))
                .when(codec).ler(contains(id.toString()));

        publicar(id.toString(), envelope(UUID.randomUUID(), id, "Carla Dias", "Pagamento não baixado."));

        ConsumerRecord<String, String> morta = aguardarNaDlt(id.toString());

        // 1 tentativa original + 3 retentativas configuradas
        verify(codec, times(4)).ler(contains(id.toString()));
        assertThat(cabecalho(morta, KafkaHeaders.DLT_EXCEPTION_MESSAGE)).contains("banco fora do ar");
        assertThat(morta.value()).contains(id.toString());
        assertThat(chamados.existsById(id)).isFalse();
    }

    // ---------------------------------------------------------------- API REST

    @Test
    void putPreencheAFaturaEmAbertoENormalizaONumero() throws Exception {
        UUID id = receberChamado("Davi Nunes", "Quero conferir minha fatura.");

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(faturaEmAberto()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroFatura").value("FAT-2026-000123"))
                .andExpect(jsonPath("$.valorFatura").value(129.90))
                .andExpect(jsonPath("$.dataVencimento").value(hoje().plusDays(7).toString()))
                .andExpect(jsonPath("$.dataPagamento").doesNotExist())
                .andExpect(jsonPath("$.formaPagamento").doesNotExist())
                .andExpect(jsonPath("$.nomeCliente").value("Davi Nunes"));

        mvc.perform(get("/api/chamados/financeiro/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroFatura").value("FAT-2026-000123"));
    }

    @Test
    void putPreencheUmaFaturaPagaEUmSegundoPutSubstituiOsDados() throws Exception {
        UUID id = receberChamado("Elisa Prado", "Paguei e continua cobrando.");

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(faturaPaga("PIX")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formaPagamento").value("PIX"))
                .andExpect(jsonPath("$.dataPagamento").value(hoje().minusDays(1).toString()));

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(faturaPaga("BOLETO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formaPagamento").value("BOLETO"));
    }

    @Test
    void putComCamposObrigatoriosAusentesDevolve400ComAListaDeViolacoes() throws Exception {
        UUID id = receberChamado("Fábio Melo", "Teste de validação.");

        String resposta = mvc.perform(put("/api/chamados/financeiro/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("VALIDACAO_FALHOU"))
                .andExpect(jsonPath("$.caminho").value("/api/chamados/financeiro/" + id))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode violacoes = json.readTree(resposta).get("violacoes");
        assertThat(violacoes).extracting(v -> v.get("campo").asText())
                .containsExactlyInAnyOrder("numeroFatura", "valorFatura", "dataVencimento");
    }

    @Test
    void putComValorZeroOuComTresCasasDecimaisDevolve400() throws Exception {
        UUID id = receberChamado("Gina Torres", "Teste de valor.");

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numeroFatura":"FAT-1","valorFatura":0,"dataVencimento":"2026-12-10"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO_FALHOU"))
                .andExpect(jsonPath("$.violacoes[0].campo").value("valorFatura"));

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numeroFatura":"FAT-1","valorFatura":10.999,"dataVencimento":"2026-12-10"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violacoes[0].campo").value("valorFatura"));
    }

    @Test
    void putComNumeroDeFaturaInvalidoDevolve400() throws Exception {
        UUID id = receberChamado("Hugo Pires", "Teste de número.");

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numeroFatura":"fatura 12 !","valorFatura":10,"dataVencimento":"2026-12-10"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violacoes[0].campo").value("numeroFatura"));
    }

    @Test
    void putComFormaDePagamentoInexistenteDevolve400EmUmaMensagemUtil() throws Exception {
        UUID id = receberChamado("Iara Campos", "Teste de enum.");

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numeroFatura":"FAT-1","valorFatura":10,"dataVencimento":"2026-12-10",
                                 "dataPagamento":"2026-01-01","formaPagamento":"CHEQUE"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_ILEGIVEL"))
                .andExpect(jsonPath("$.violacoes[0].campo").value("formaPagamento"))
                .andExpect(jsonPath("$.violacoes[0].problema").value(org.hamcrest.Matchers.containsString("PIX")));
    }

    @Test
    void putComDataNoFormatoBrasileiroDevolve400ExplicandoOFormato() throws Exception {
        UUID id = receberChamado("Joana Vaz", "Teste de data.");

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numeroFatura":"FAT-1","valorFatura":10,"dataVencimento":"31/12/2026"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_ILEGIVEL"))
                .andExpect(jsonPath("$.violacoes[0].campo").value("dataVencimento"))
                .andExpect(jsonPath("$.violacoes[0].problema").value(org.hamcrest.Matchers.containsString("yyyy-MM-dd")));
    }

    @Test
    void putComPagamentoNoFuturoDevolve400ComCodigoProprio() throws Exception {
        UUID id = receberChamado("Kleber Dutra", "Teste de regra.");

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numeroFatura":"FAT-1","valorFatura":10,"dataVencimento":"%s",
                                 "dataPagamento":"%s","formaPagamento":"PIX"}"""
                                .formatted(hoje(), hoje().plusDays(2))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("COBRANCA_INCONSISTENTE"))
                .andExpect(jsonPath("$.violacoes[0].campo").value("dataPagamento"));
    }

    @Test
    void putComPagamentoSemFormaDevolve400ComCodigoProprio() throws Exception {
        UUID id = receberChamado("Lia Matos", "Teste de regra.");

        mvc.perform(put("/api/chamados/financeiro/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numeroFatura":"FAT-1","valorFatura":10,"dataVencimento":"%s","dataPagamento":"%s"}"""
                                .formatted(hoje(), hoje())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("COBRANCA_INCONSISTENTE"))
                .andExpect(jsonPath("$.violacoes[0].campo").value("formaPagamento"));
    }

    @Test
    void putEmChamadoInexistenteDevolve404() throws Exception {
        mvc.perform(put("/api/chamados/financeiro/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content(faturaEmAberto()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CHAMADO_FINANCEIRO_NAO_ENCONTRADO"));
    }

    @Test
    void getEmChamadoInexistenteDevolve404() throws Exception {
        mvc.perform(get("/api/chamados/financeiro/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.codigo").value("CHAMADO_FINANCEIRO_NAO_ENCONTRADO"));
    }

    @Test
    void getComIdQueNaoEhUuidDevolve400() throws Exception {
        mvc.perform(get("/api/chamados/financeiro/{id}", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void listagemPodeSerFiltradaPorPagamento() throws Exception {
        UUID pago = receberChamado("Marcos Leal", "Já paguei.");
        UUID emAberto = receberChamado("Nair Costa", "Ainda não paguei.");
        mvc.perform(put("/api/chamados/financeiro/{id}", pago).contentType(MediaType.APPLICATION_JSON)
                        .content(faturaPaga("CARTAO")))
                .andExpect(status().isOk());
        mvc.perform(put("/api/chamados/financeiro/{id}", emAberto).contentType(MediaType.APPLICATION_JSON)
                        .content(faturaEmAberto()))
                .andExpect(status().isOk());

        String soPagos = mvc.perform(get("/api/chamados/financeiro").param("pago", "true"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String soEmAberto = mvc.perform(get("/api/chamados/financeiro").param("pago", "false"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String todos = mvc.perform(get("/api/chamados/financeiro"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(soPagos).contains(pago.toString()).doesNotContain(emAberto.toString());
        assertThat(soEmAberto).contains(emAberto.toString()).doesNotContain(pago.toString());
        assertThat(todos).contains(pago.toString()).contains(emAberto.toString());
    }
}
