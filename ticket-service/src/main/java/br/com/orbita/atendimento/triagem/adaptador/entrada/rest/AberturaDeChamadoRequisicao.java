package br.com.orbita.atendimento.triagem.adaptador.entrada.rest;

import br.com.orbita.atendimento.triagem.aplicacao.porta.entrada.GestaoDeChamados.AberturaDeChamado;
import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;

/**
 * Corpo do POST /api/chamados. Sem anotações de validação de propósito, a validação é toda
 * do domínio, que devolve todos os problemas de uma vez.
 */
public record AberturaDeChamadoRequisicao(String nomeCliente, String email, String telefone,
                                          CategoriaChamado categoria, String descricao) {

    AberturaDeChamado paraComando() {
        return new AberturaDeChamado(nomeCliente, email, telefone, categoria, descricao);
    }
}
