package br.com.orbita.atendimento.triagem.adaptador.saida.persistencia;

import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeChamados;
import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import br.com.orbita.atendimento.triagem.dominio.StatusChamado;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
class AdaptadorDeChamados implements RepositorioDeChamados {

    private final ChamadoJpaRepo repo;

    AdaptadorDeChamados(ChamadoJpaRepo repo) {
        this.repo = repo;
    }

    @Override
    public void salvar(Chamado chamado) {
        repo.save(ChamadoEntidade.de(chamado));
    }

    @Override
    public Optional<Chamado> buscarPorId(UUID id) {
        return repo.findById(id).map(ChamadoEntidade::paraDominio);
    }

    @Override
    public List<Chamado> listar(CategoriaChamado categoria, StatusChamado status) {
        Specification<ChamadoEntidade> filtro = (raiz, consulta, construtor) -> construtor.conjunction();
        if (categoria != null) {
            filtro = filtro.and((raiz, consulta, construtor) -> construtor.equal(raiz.get("categoria"), categoria));
        }
        if (status != null) {
            filtro = filtro.and((raiz, consulta, construtor) -> construtor.equal(raiz.get("status"), status));
        }
        return repo.findAll(filtro, Sort.by(Sort.Direction.DESC, "dataAbertura"))
                .stream()
                .map(ChamadoEntidade::paraDominio)
                .toList();
    }
}
