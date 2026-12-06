package br.com.orbita.atendimento.triagem.aplicacao.servico;

import br.com.orbita.atendimento.triagem.aplicacao.porta.entrada.ConsultaDeChamados;
import br.com.orbita.atendimento.triagem.aplicacao.porta.entrada.GestaoDeChamados;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.AgendadorDeEncaminhamento;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeChamados;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import br.com.orbita.atendimento.triagem.dominio.ChamadoNaoEncontradoException;
import br.com.orbita.atendimento.triagem.dominio.DadosDeChamadoInvalidosException;
import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.StatusChamado;
import br.com.orbita.atendimento.triagem.dominio.TipoEventoHistorico;
import br.com.orbita.atendimento.triagem.dominio.Violacao;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orquestra os casos de uso da triagem. Cada método público é UMA transação:
 * chamado, histórico e pedido de encaminhamento são gravados juntos ou não são gravados.
 *
 * Esta classe não tem anotação de componente de propósito. Ela é registrada como bean
 * em ConfiguracaoDaAplicacao, para que o pacote de aplicação não dependa de estereótipos do Spring.
 */
@Transactional
public class ServicoDeTriagem implements GestaoDeChamados, ConsultaDeChamados {

    private static final int MOTIVO_MAXIMO = 300;

    private final RepositorioDeChamados chamados;
    private final RepositorioDeHistorico historico;
    private final AgendadorDeEncaminhamento encaminhamento;
    private final Clock relogio;

    public ServicoDeTriagem(RepositorioDeChamados chamados, RepositorioDeHistorico historico,
                            AgendadorDeEncaminhamento encaminhamento, Clock relogio) {
        this.chamados = chamados;
        this.historico = historico;
        this.encaminhamento = encaminhamento;
        this.relogio = relogio;
    }

    @Override
    public Chamado abrir(AberturaDeChamado comando) {
        var agora = relogio.instant();

        Chamado chamado = Chamado.abrir(UUID.randomUUID(), agora, comando.nomeCliente(), comando.email(),
                comando.telefone(), comando.categoria(), comando.descricao());

        chamados.salvar(chamado);
        historico.registrar(EventoDeHistorico.novo(chamado.id(), TipoEventoHistorico.ABERTO,
                "Chamado aberto e triado para o setor " + chamado.categoria(), agora));
        encaminhamento.agendar(chamado, agora);

        return chamado;
    }

    @Override
    public Chamado fechar(UUID id, String motivo) {
        String motivoLimpo = motivo == null ? "" : motivo.trim();
        if (motivoLimpo.length() > MOTIVO_MAXIMO) {
            throw new DadosDeChamadoInvalidosException(List.of(
                    new Violacao("motivo", "deve ter no máximo " + MOTIVO_MAXIMO + " caracteres")));
        }

        Chamado chamado = chamados.buscarPorId(id).orElseThrow(() -> new ChamadoNaoEncontradoException(id));
        chamado.fechar();
        chamados.salvar(chamado);

        String detalhe = motivoLimpo.isEmpty() ? "Atendimento encerrado" : motivoLimpo;
        historico.registrar(EventoDeHistorico.novo(id, TipoEventoHistorico.FECHADO, detalhe, relogio.instant()));

        return chamado;
    }

    @Override
    @Transactional(readOnly = true)
    public Chamado buscar(UUID id) {
        return chamados.buscarPorId(id).orElseThrow(() -> new ChamadoNaoEncontradoException(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Chamado> listar(CategoriaChamado categoria, StatusChamado status) {
        return chamados.listar(categoria, status);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventoDeHistorico> historico(UUID id) {
        // Garante o 404 quando o chamado não existe, em vez de devolver uma lista vazia enganosa.
        chamados.buscarPorId(id).orElseThrow(() -> new ChamadoNaoEncontradoException(id));
        return historico.listarPorChamado(id);
    }
}
