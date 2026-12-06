package br.com.orbita.atendimento.triagem.adaptador.saida.persistencia;

import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class AdaptadorDeHistorico implements RepositorioDeHistorico {

    private final HistoricoJpaRepo repo;

    AdaptadorDeHistorico(HistoricoJpaRepo repo) {
        this.repo = repo;
    }

    @Override
    public void registrar(EventoDeHistorico evento) {
        repo.save(HistoricoEntidade.de(evento));
    }

    @Override
    public List<EventoDeHistorico> listarPorChamado(UUID chamadoId) {
        return repo.findByChamadoIdOrderByOcorridoEmAsc(chamadoId).stream()
                .map(HistoricoEntidade::paraDominio)
                .toList();
    }
}
