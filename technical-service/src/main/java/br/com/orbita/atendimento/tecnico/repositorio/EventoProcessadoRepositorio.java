package br.com.orbita.atendimento.tecnico.repositorio;

import br.com.orbita.atendimento.tecnico.modelo.EventoProcessado;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoProcessadoRepositorio extends JpaRepository<EventoProcessado, UUID> {
}
