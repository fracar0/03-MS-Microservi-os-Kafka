package br.com.orbita.atendimento.triagem.adaptador.saida.persistencia;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaidaEventoJpaRepo extends JpaRepository<SaidaEventoEntidade, UUID> {

    /** Mensagens ainda não entregues, as mais antigas primeiro para preservar a ordem. */
    List<SaidaEventoEntidade> findByPublicadoEmIsNullOrderByCriadoEmAsc(Pageable limite);

    long countByPublicadoEmIsNull();
}
