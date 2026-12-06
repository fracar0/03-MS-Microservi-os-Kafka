package br.com.orbita.atendimento.triagem.adaptador.saida.mensageria;

import br.com.orbita.atendimento.triagem.adaptador.saida.persistencia.SaidaEventoEntidade;
import br.com.orbita.atendimento.triagem.adaptador.saida.persistencia.SaidaEventoJpaRepo;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.AgendadorDeEncaminhamento;
import br.com.orbita.atendimento.triagem.configuracao.PropriedadesTriagem;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Faz a TRIAGEM e guarda a mensagem na caixa de saída (outbox).
 *
 * Este método roda dentro da transação do caso de uso. Por isso a mensagem só existe
 * se o chamado também existir, e vice-versa. A entrega ao Kafka acontece depois, no RelayDeSaida.
 */
@Component
class AgendadorDeEncaminhamentoPorOutbox implements AgendadorDeEncaminhamento {

    private final SaidaEventoJpaRepo saida;
    private final PropriedadesTriagem propriedades;
    private final CodecDeEnvelope codec;

    AgendadorDeEncaminhamentoPorOutbox(SaidaEventoJpaRepo saida, PropriedadesTriagem propriedades, CodecDeEnvelope codec) {
        this.saida = saida;
        this.propriedades = propriedades;
        this.codec = codec;
    }

    @Override
    public void agendar(Chamado chamado, Instant agora) {
        UUID idDoEvento = UUID.randomUUID();

        var payload = new EnvelopeDeEvento.PayloadDoChamado(chamado.id(), chamado.nomeCliente(), chamado.descricao());
        var envelope = new EnvelopeDeEvento(idDoEvento, EnvelopeDeEvento.TIPO_CHAMADO_ENCAMINHADO,
                EnvelopeDeEvento.VERSAO_ATUAL, agora, EnvelopeDeEvento.ORIGEM, payload);

        // A categoria decide o tópico de destino.
        String topico = propriedades.topicos().paraCategoria(chamado.categoria());

        saida.save(SaidaEventoEntidade.nova(idDoEvento, chamado.id(), topico, chamado.id().toString(),
                EnvelopeDeEvento.TIPO_CHAMADO_ENCAMINHADO, codec.escrever(envelope), agora));
    }
}
