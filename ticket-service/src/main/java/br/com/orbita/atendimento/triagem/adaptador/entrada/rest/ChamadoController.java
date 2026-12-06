package br.com.orbita.atendimento.triagem.adaptador.entrada.rest;

import br.com.orbita.atendimento.triagem.aplicacao.porta.entrada.ConsultaDeChamados;
import br.com.orbita.atendimento.triagem.aplicacao.porta.entrada.GestaoDeChamados;
import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import br.com.orbita.atendimento.triagem.dominio.StatusChamado;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Adaptador de entrada HTTP. Só traduz entre JSON e os casos de uso, sem regra de negócio. */
@RestController
@RequestMapping("/api/chamados")
class ChamadoController {

    private final GestaoDeChamados gestao;
    private final ConsultaDeChamados consulta;

    ChamadoController(GestaoDeChamados gestao, ConsultaDeChamados consulta) {
        this.gestao = gestao;
        this.consulta = consulta;
    }

    /** Abrir chamado. Responde 201 com o cabeçalho Location apontando para o novo recurso. */
    @PostMapping
    ResponseEntity<ChamadoResposta> abrir(@RequestBody AberturaDeChamadoRequisicao requisicao) {
        Chamado chamado = gestao.abrir(requisicao.paraComando());
        URI local = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}").buildAndExpand(chamado.id()).toUri();
        return ResponseEntity.created(local).body(ChamadoResposta.de(chamado));
    }

    @GetMapping("/{id}")
    ChamadoResposta consultar(@PathVariable UUID id) {
        return ChamadoResposta.de(consulta.buscar(id));
    }

    /** Listar chamados. Os filtros "categoria" e "status" são opcionais. */
    @GetMapping
    List<ChamadoResposta> listar(@RequestParam(required = false) CategoriaChamado categoria,
                                 @RequestParam(required = false) StatusChamado status) {
        return consulta.listar(categoria, status).stream().map(ChamadoResposta::de).toList();
    }

    @GetMapping("/{id}/historico")
    List<EventoDeHistoricoResposta> historico(@PathVariable UUID id) {
        return consulta.historico(id).stream().map(EventoDeHistoricoResposta::de).toList();
    }

    /**
     * EXTENSÃO ao enunciado, que não define como um chamado é fechado.
     * O corpo é opcional e pode trazer um "motivo".
     */
    @PostMapping("/{id}/fechamento")
    ChamadoResposta fechar(@PathVariable UUID id, @RequestBody(required = false) FechamentoRequisicao requisicao) {
        String motivo = requisicao == null ? null : requisicao.motivo();
        return ChamadoResposta.de(gestao.fechar(id, motivo));
    }
}
