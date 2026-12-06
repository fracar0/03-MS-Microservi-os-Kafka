package br.com.orbita.atendimento.triagem.aplicacao.porta.saida;

import br.com.orbita.atendimento.triagem.dominio.Chamado;
import java.time.Instant;

/**
 * Porta de saída para pedir que o chamado seja entregue ao setor responsável.
 *
 * O domínio não sabe se isso vira Kafka, fila em memória ou e-mail. Quem implementa
 * é obrigado a participar da transação em andamento, para que o pedido de
 * encaminhamento nasça junto com o chamado.
 */
public interface AgendadorDeEncaminhamento {

    void agendar(Chamado chamado, Instant agora);
}
