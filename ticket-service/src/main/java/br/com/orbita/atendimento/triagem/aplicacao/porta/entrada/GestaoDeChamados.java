package br.com.orbita.atendimento.triagem.aplicacao.porta.entrada;

import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import java.util.UUID;

/** Porta de entrada para as ações que MUDAM o estado dos chamados. */
public interface GestaoDeChamados {

    Chamado abrir(AberturaDeChamado comando);

    Chamado fechar(UUID id, String motivo);

    /** Dados brutos de abertura. A validação acontece dentro do domínio. */
    record AberturaDeChamado(String nomeCliente, String email, String telefone,
                             CategoriaChamado categoria, String descricao) {
    }
}
