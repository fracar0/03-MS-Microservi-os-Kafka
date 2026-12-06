package br.com.orbita.atendimento.tecnico.excecao;

import java.util.UUID;

public class ChamadoTecnicoNaoEncontradoException extends RuntimeException {

    public ChamadoTecnicoNaoEncontradoException(UUID id) {
        super("Não existe chamado técnico com o id " + id
                + ". Se o chamado acabou de ser aberto, a mensagem do Kafka pode ainda não ter chegado");
    }
}
