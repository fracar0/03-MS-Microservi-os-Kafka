package br.com.orbita.atendimento.tecnico.repositorio;

import br.com.orbita.atendimento.tecnico.modelo.ChamadoTecnico;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChamadoTecnicoRepositorio extends JpaRepository<ChamadoTecnico, UUID> {

    List<ChamadoTecnico> findAllByOrderByRecebidoEmDesc();

    List<ChamadoTecnico> findByNecessitaVisitaOrderByRecebidoEmDesc(Boolean necessitaVisita);
}
