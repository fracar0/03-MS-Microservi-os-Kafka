package br.com.orbita.atendimento.triagem.adaptador.saida.persistencia;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ChamadoJpaRepo extends JpaRepository<ChamadoEntidade, UUID>, JpaSpecificationExecutor<ChamadoEntidade> {
}
