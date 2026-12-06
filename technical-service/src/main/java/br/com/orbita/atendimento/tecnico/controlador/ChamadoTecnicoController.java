package br.com.orbita.atendimento.tecnico.controlador;

import br.com.orbita.atendimento.tecnico.dto.AtualizacaoTecnicaRequisicao;
import br.com.orbita.atendimento.tecnico.dto.ChamadoTecnicoResposta;
import br.com.orbita.atendimento.tecnico.mapeador.MapeadorChamadoTecnico;
import br.com.orbita.atendimento.tecnico.servico.ServicoDeAtendimentoTecnico;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chamados/tecnico")
class ChamadoTecnicoController {

    private final ServicoDeAtendimentoTecnico servico;
    private final MapeadorChamadoTecnico mapeador;

    ChamadoTecnicoController(ServicoDeAtendimentoTecnico servico, MapeadorChamadoTecnico mapeador) {
        this.servico = servico;
        this.mapeador = mapeador;
    }

    /** Atualizar os dados do chamado (preenche o diagnóstico técnico). */
    @PutMapping("/{id}")
    ChamadoTecnicoResposta atualizar(@PathVariable UUID id, @Valid @RequestBody AtualizacaoTecnicaRequisicao corpo) {
        return mapeador.paraResposta(servico.atualizar(id, corpo));
    }

    @GetMapping("/{id}")
    ChamadoTecnicoResposta consultar(@PathVariable UUID id) {
        return mapeador.paraResposta(servico.buscar(id));
    }

    /** Listar chamados técnicos. O filtro "necessitaVisita" é opcional. */
    @GetMapping
    List<ChamadoTecnicoResposta> listar(@RequestParam(required = false) Boolean necessitaVisita) {
        return servico.listar(necessitaVisita).stream().map(mapeador::paraResposta).toList();
    }
}
