package br.com.orbita.atendimento.tecnico.servico;

import br.com.orbita.atendimento.tecnico.excecao.EnvelopeInvalidoException;
import br.com.orbita.atendimento.tecnico.mensageria.EnvelopeDeEvento;
import br.com.orbita.atendimento.tecnico.modelo.ChamadoTecnico;
import br.com.orbita.atendimento.tecnico.modelo.EventoProcessado;
import br.com.orbita.atendimento.tecnico.repositorio.ChamadoTecnicoRepositorio;
import br.com.orbita.atendimento.tecnico.repositorio.EventoProcessadoRepositorio;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aplica no banco um evento vindo do Kafka.
 *
 * Idempotência em duas camadas, dentro da mesma transação:
 * 1. O eventId já foi processado? Então ignora, é uma reentrega do mesmo evento.
 * 2. O chamado já existe? Então preserva os dados atuais (um PUT não pode ser desfeito por um reenvio).
 */
@Service
public class IngestaoDeChamadoTecnico {

    private static final int NOME_MAXIMO = 120;
    private static final int DESCRICAO_MAXIMA = 1000;

    private final ChamadoTecnicoRepositorio chamados;
    private final EventoProcessadoRepositorio eventosProcessados;
    private final Clock relogio;

    IngestaoDeChamadoTecnico(ChamadoTecnicoRepositorio chamados, EventoProcessadoRepositorio eventosProcessados,
                             Clock relogio) {
        this.chamados = chamados;
        this.eventosProcessados = eventosProcessados;
        this.relogio = relogio;
    }

    @Transactional
    public ResultadoDaIngestao ingerir(EnvelopeDeEvento envelope) {
        validar(envelope);

        if (eventosProcessados.existsById(envelope.eventId())) {
            return ResultadoDaIngestao.EVENTO_DUPLICADO;
        }

        var agora = relogio.instant();
        eventosProcessados.save(new EventoProcessado(envelope.eventId(), agora));

        var dados = envelope.payload();
        if (chamados.existsById(dados.id())) {
            return ResultadoDaIngestao.CHAMADO_JA_EXISTENTE;
        }

        chamados.save(ChamadoTecnico.recebido(dados.id(), dados.nomeCliente().trim(), dados.descricao().trim(), agora));
        return ResultadoDaIngestao.CRIADO;
    }

    /** Confere o contrato. Qualquer falha aqui é definitiva e vai direto para a dead letter topic. */
    private void validar(EnvelopeDeEvento e) {
        if (e.eventId() == null) {
            throw new EnvelopeInvalidoException("O envelope não traz eventId");
        }
        if (!EnvelopeDeEvento.TIPO_ESPERADO.equals(e.tipo())) {
            throw new EnvelopeInvalidoException("Tipo de evento não suportado: " + e.tipo());
        }
        if (e.versao() == null || e.versao() != EnvelopeDeEvento.VERSAO_SUPORTADA) {
            throw new EnvelopeInvalidoException("Versão do contrato não suportada: " + e.versao());
        }
        var p = e.payload();
        if (p == null || p.id() == null) {
            throw new EnvelopeInvalidoException("O payload não traz o id do chamado");
        }
        if (p.nomeCliente() == null || p.nomeCliente().isBlank() || p.nomeCliente().trim().length() > NOME_MAXIMO) {
            throw new EnvelopeInvalidoException("nomeCliente ausente ou maior que " + NOME_MAXIMO + " caracteres");
        }
        if (p.descricao() == null || p.descricao().isBlank() || p.descricao().trim().length() > DESCRICAO_MAXIMA) {
            throw new EnvelopeInvalidoException("descricao ausente ou maior que " + DESCRICAO_MAXIMA + " caracteres");
        }
    }
}
