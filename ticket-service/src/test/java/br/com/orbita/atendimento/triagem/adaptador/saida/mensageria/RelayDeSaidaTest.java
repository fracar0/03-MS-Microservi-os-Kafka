package br.com.orbita.atendimento.triagem.adaptador.saida.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.orbita.atendimento.triagem.adaptador.saida.persistencia.SaidaEventoEntidade;
import br.com.orbita.atendimento.triagem.adaptador.saida.persistencia.SaidaEventoJpaRepo;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeHistorico;
import br.com.orbita.atendimento.triagem.configuracao.PropriedadesTriagem;
import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.TipoEventoHistorico;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Verifica o comportamento do relay quando o Kafka responde e quando ele falha. */
class RelayDeSaidaTest {

    private static final Instant AGORA = Instant.parse("2026-12-06T15:00:00Z");

    private SaidaEventoJpaRepo saida;
    private RepositorioDeHistorico historico;
    private KafkaTemplate<String, String> kafka;
    private RelayDeSaida relay;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void preparar() {
        saida = mock(SaidaEventoJpaRepo.class);
        historico = mock(RepositorioDeHistorico.class);
        kafka = mock(KafkaTemplate.class);
        var transacao = new TransactionTemplate(mock(PlatformTransactionManager.class));
        var propriedades = new PropriedadesTriagem(
                new PropriedadesTriagem.Topicos("chamado-tecnico", "chamado-financeiro", 3, (short) 1),
                new PropriedadesTriagem.Outbox(500, 50, 1000));
        relay = new RelayDeSaida(saida, historico, kafka, transacao, propriedades, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    private SaidaEventoEntidade evento(UUID chamadoId, String topico) {
        return SaidaEventoEntidade.nova(UUID.randomUUID(), chamadoId, topico, chamadoId.toString(),
                "CHAMADO_ENCAMINHADO", "{\"corpo\":true}", AGORA.minusSeconds(5));
    }

    @Test
    @SuppressWarnings("unchecked")
    void quandoOKafkaConfirmaMarcaComoPublicadoERegistraOHistorico() {
        UUID chamadoId = UUID.randomUUID();
        SaidaEventoEntidade pendente = evento(chamadoId, "chamado-tecnico");
        when(saida.findByPublicadoEmIsNullOrderByCriadoEmAsc(any(Pageable.class))).thenReturn(List.of(pendente));
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        relay.executar();

        assertThat(pendente.getPublicadoEm()).isEqualTo(AGORA);
        assertThat(pendente.getUltimoErro()).isNull();

        ArgumentCaptor<EventoDeHistorico> capturado = ArgumentCaptor.forClass(EventoDeHistorico.class);
        verify(historico).registrar(capturado.capture());
        assertThat(capturado.getValue().tipo()).isEqualTo(TipoEventoHistorico.ENCAMINHADO);
        assertThat(capturado.getValue().chamadoId()).isEqualTo(chamadoId);

        ArgumentCaptor<ProducerRecord<String, String>> registro = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafka).send(registro.capture());
        assertThat(registro.getValue().topic()).isEqualTo("chamado-tecnico");
        assertThat(registro.getValue().key()).isEqualTo(chamadoId.toString());
        assertThat(registro.getValue().headers().lastHeader("correlation-id")).isNotNull();
        assertThat(registro.getValue().headers().lastHeader("tipo-evento")).isNotNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void quandoOKafkaFalhaNaoMarcaNadaEPreservaAOrdem() {
        SaidaEventoEntidade primeiro = evento(UUID.randomUUID(), "chamado-tecnico");
        SaidaEventoEntidade segundo = evento(UUID.randomUUID(), "chamado-financeiro");
        when(saida.findByPublicadoEmIsNullOrderByCriadoEmAsc(any(Pageable.class))).thenReturn(List.of(primeiro, segundo));
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("kafka fora do ar")));

        relay.executar();

        assertThat(primeiro.getPublicadoEm()).isNull();
        assertThat(primeiro.getTentativas()).isEqualTo(1);
        assertThat(primeiro.getUltimoErro()).contains("kafka fora do ar");
        assertThat(segundo.getTentativas()).isZero();
        verify(kafka, times(1)).send(any(ProducerRecord.class));
        verify(historico, never()).registrar(any());
    }

    @Test
    void semPendenciasNaoFazNada() {
        when(saida.findByPublicadoEmIsNullOrderByCriadoEmAsc(any(Pageable.class))).thenReturn(List.of());

        relay.executar();

        verify(historico, never()).registrar(any());
    }
}
