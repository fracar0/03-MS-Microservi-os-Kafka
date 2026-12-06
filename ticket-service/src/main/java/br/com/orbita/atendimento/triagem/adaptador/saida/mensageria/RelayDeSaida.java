package br.com.orbita.atendimento.triagem.adaptador.saida.mensageria;

import br.com.orbita.atendimento.triagem.adaptador.saida.persistencia.SaidaEventoEntidade;
import br.com.orbita.atendimento.triagem.adaptador.saida.persistencia.SaidaEventoJpaRepo;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeHistorico;
import br.com.orbita.atendimento.triagem.configuracao.PropriedadesTriagem;
import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.TipoEventoHistorico;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Entrega ao Kafka as mensagens guardadas na caixa de saída.
 *
 * A cada ciclo, em UMA transação, ele envia, espera a confirmação do broker, marca a mensagem
 * como publicada e registra o evento ENCAMINHADO no histórico. Se o Kafka estiver fora do ar,
 * a transação termina sem marcar nada e a mensagem será tentada de novo no ciclo seguinte.
 *
 * Garantia oferecida: "pelo menos uma vez". Uma queda entre o envio e o commit pode duplicar
 * a mensagem, e é por isso que os consumidores são idempotentes pelo eventId.
 */
@Component
public class RelayDeSaida {

    private static final Logger log = LoggerFactory.getLogger(RelayDeSaida.class);

    private final SaidaEventoJpaRepo saida;
    private final RepositorioDeHistorico historico;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transacao;
    private final PropriedadesTriagem propriedades;
    private final Clock relogio;

    RelayDeSaida(SaidaEventoJpaRepo saida, RepositorioDeHistorico historico, KafkaTemplate<String, String> kafka,
                 TransactionTemplate transacao, PropriedadesTriagem propriedades, Clock relogio) {
        this.saida = saida;
        this.historico = historico;
        this.kafka = kafka;
        this.transacao = transacao;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${orbita.triagem.outbox.intervalo-ms:500}")
    public void executar() {
        try {
            transacao.executeWithoutResult(status -> despacharLote());
        } catch (RuntimeException e) {
            log.warn("Falha ao processar a caixa de saída, será tentado de novo no próximo ciclo: {}", e.toString());
        }
    }

    private void despacharLote() {
        List<SaidaEventoEntidade> pendentes = saida.findByPublicadoEmIsNullOrderByCriadoEmAsc(
                PageRequest.of(0, propriedades.outbox().tamanhoDoLote()));

        for (SaidaEventoEntidade evento : pendentes) {
            try {
                kafka.send(montarRegistro(evento))
                        .get(propriedades.outbox().timeoutDeEnvioMs(), TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                evento.registrarFalha("interrompido durante o envio");
                return;
            } catch (ExecutionException | TimeoutException | RuntimeException e) {
                evento.registrarFalha(e.toString());
                log.warn("Kafka indisponível ou recusou o evento {} (tentativa {}): {}",
                        evento.getId(), evento.getTentativas(), e.toString());
                // Para o lote aqui. Assim as mensagens seguintes não passam na frente desta.
                return;
            }

            Instant agora = relogio.instant();
            evento.marcarPublicado(agora);
            historico.registrar(EventoDeHistorico.novo(evento.getChamadoId(), TipoEventoHistorico.ENCAMINHADO,
                    "Mensagem entregue ao tópico " + evento.getTopico(), agora));
            log.info("Chamado {} encaminhado ao tópico {}", evento.getChamadoId(), evento.getTopico());
        }
    }

    private ProducerRecord<String, String> montarRegistro(SaidaEventoEntidade evento) {
        // A chave é o id do chamado. Mensagens do mesmo chamado caem sempre na mesma partição.
        var registro = new ProducerRecord<>(evento.getTopico(), evento.getChave(), evento.getCorpo());
        registro.headers().add("tipo-evento", bytes(evento.getTipoEvento()));
        registro.headers().add("id-do-evento", bytes(evento.getId().toString()));
        registro.headers().add("correlation-id", bytes(evento.getChamadoId().toString()));
        registro.headers().add("origem", bytes(EnvelopeDeEvento.ORIGEM));
        return registro;
    }

    private static byte[] bytes(String valor) {
        return valor.getBytes(StandardCharsets.UTF_8);
    }
}
