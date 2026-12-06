package br.com.orbita.atendimento.financeiro.excecao;

import java.util.UUID;

public class ChamadoFinanceiroNaoEncontradoException extends RuntimeException {

    public ChamadoFinanceiroNaoEncontradoException(UUID id) {
        super("Não existe chamado financeiro com o id " + id
                + ". Se o chamado acabou de ser aberto, a mensagem do Kafka pode ainda não ter chegado");
    }
}
