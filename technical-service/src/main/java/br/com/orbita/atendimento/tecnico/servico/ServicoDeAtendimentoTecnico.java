package br.com.orbita.atendimento.tecnico.servico;

import br.com.orbita.atendimento.tecnico.dto.AtualizacaoTecnicaRequisicao;
import br.com.orbita.atendimento.tecnico.excecao.ChamadoTecnicoNaoEncontradoException;
import br.com.orbita.atendimento.tecnico.excecao.DiagnosticoInvalidoException;
import br.com.orbita.atendimento.tecnico.modelo.ChamadoTecnico;
import br.com.orbita.atendimento.tecnico.repositorio.ChamadoTecnicoRepositorio;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso expostos pela API do atendimento técnico. */
@Service
public class ServicoDeAtendimentoTecnico {

    private final ChamadoTecnicoRepositorio chamados;
    private final Clock relogio;

    ServicoDeAtendimentoTecnico(ChamadoTecnicoRepositorio chamados, Clock relogio) {
        this.chamados = chamados;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public ChamadoTecnico buscar(UUID id) {
        return chamados.findById(id).orElseThrow(() -> new ChamadoTecnicoNaoEncontradoException(id));
    }

    /** O filtro é opcional. Quando nulo, devolve todos, do mais recente para o mais antigo. */
    @Transactional(readOnly = true)
    public List<ChamadoTecnico> listar(Boolean necessitaVisita) {
        if (necessitaVisita == null) {
            return chamados.findAllByOrderByRecebidoEmDesc();
        }
        return chamados.findByNecessitaVisitaOrderByRecebidoEmDesc(necessitaVisita);
    }

    @Transactional
    public ChamadoTecnico atualizar(UUID id, AtualizacaoTecnicaRequisicao dados) {
        ChamadoTecnico chamado = chamados.findById(id)
                .orElseThrow(() -> new ChamadoTecnicoNaoEncontradoException(id));

        String endereco = dados.enderecoInstalacao() == null ? null : dados.enderecoInstalacao().trim();
        var avaliacao = RegrasDeDiagnostico.avaliar(dados.velocidadeContratada(), dados.velocidadeInformada(),
                dados.possuiSinal(), dados.necessitaVisita(), endereco);
        if (!avaliacao.valida()) {
            throw new DiagnosticoInvalidoException(avaliacao.violacoes());
        }

        chamado.registrarDiagnostico(dados.tipoConexao(), dados.velocidadeContratada(),
                dados.velocidadeInformada(), dados.possuiSinal(),
                endereco == null || endereco.isEmpty() ? null : endereco,
                avaliacao.necessitaVisita(), relogio.instant());
        return chamados.save(chamado);
    }
}
