package br.com.orbita.atendimento.triagem.adaptador.entrada.rest;

import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import br.com.orbita.atendimento.triagem.dominio.StatusChamado;
import java.time.Instant;
import java.util.UUID;

/** Atributos exatamente como o enunciado define para o chamado. */
public record ChamadoResposta(UUID id, String nomeCliente, String email, String telefone,
                              CategoriaChamado categoria, String descricao,
                              StatusChamado status, Instant dataAbertura) {

    static ChamadoResposta de(Chamado c) {
        return new ChamadoResposta(c.id(), c.nomeCliente(), c.email(), c.telefone().valor(),
                c.categoria(), c.descricao(), c.status(), c.dataAbertura());
    }
}
