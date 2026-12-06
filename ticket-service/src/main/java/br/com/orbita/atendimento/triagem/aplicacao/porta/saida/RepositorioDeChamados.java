package br.com.orbita.atendimento.triagem.aplicacao.porta.saida;

import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import br.com.orbita.atendimento.triagem.dominio.StatusChamado;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de saída para guardar e recuperar chamados. */
public interface RepositorioDeChamados {

    void salvar(Chamado chamado);

    Optional<Chamado> buscarPorId(UUID id);

    List<Chamado> listar(CategoriaChamado categoria, StatusChamado status);
}
