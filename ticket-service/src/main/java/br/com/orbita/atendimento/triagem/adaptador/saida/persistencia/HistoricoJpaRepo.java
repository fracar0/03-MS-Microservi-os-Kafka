package br.com.orbita.atendimento.triagem.adaptador.saida.persistencia;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface HistoricoJpaRepo extends JpaRepository<HistoricoEntidade, UUID> {

    List<HistoricoEntidade> findByChamadoIdOrderByOcorridoEmAsc(UUID chamadoId);
}
