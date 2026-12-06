package br.com.orbita.atendimento.triagem.dominio;

import java.util.UUID;

public class ChamadoNaoEncontradoException extends RuntimeException {

    private final UUID id;

    public ChamadoNaoEncontradoException(UUID id) {
        super("Não existe chamado com o id " + id);
        this.id = id;
    }

    public UUID id() {
        return id;
    }
}
