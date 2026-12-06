package br.com.orbita.atendimento.triagem.dominio;

import java.util.UUID;

public class ChamadoJaFechadoException extends RuntimeException {

    private final UUID id;

    public ChamadoJaFechadoException(UUID id) {
        super("O chamado " + id + " já está fechado");
        this.id = id;
    }

    public UUID id() {
        return id;
    }
}
