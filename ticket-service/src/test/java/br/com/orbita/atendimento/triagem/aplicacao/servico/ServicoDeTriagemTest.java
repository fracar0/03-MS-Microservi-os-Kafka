package br.com.orbita.atendimento.triagem.aplicacao.servico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.orbita.atendimento.triagem.aplicacao.porta.entrada.GestaoDeChamados.AberturaDeChamado;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.AgendadorDeEncaminhamento;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeChamados;
import br.com.orbita.atendimento.triagem.aplicacao.porta.saida.RepositorioDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.CategoriaChamado;
import br.com.orbita.atendimento.triagem.dominio.Chamado;
import br.com.orbita.atendimento.triagem.dominio.ChamadoJaFechadoException;
import br.com.orbita.atendimento.triagem.dominio.ChamadoNaoEncontradoException;
import br.com.orbita.atendimento.triagem.dominio.DadosDeChamadoInvalidosException;
import br.com.orbita.atendimento.triagem.dominio.EventoDeHistorico;
import br.com.orbita.atendimento.triagem.dominio.StatusChamado;
import br.com.orbita.atendimento.triagem.dominio.TipoEventoHistorico;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Testa os casos de uso SEM Spring, SEM banco e SEM Kafka. Só é possível porque a
 * arquitetura hexagonal troca os adaptadores reais por versões em memória.
 */
class ServicoDeTriagemTest {

    private static final Instant AGORA = Instant.parse("2026-12-06T15:00:00Z");

    private RepositorioEmMemoria chamados;
    private HistoricoEmMemoria historico;
    private AgendadorEspiao encaminhamento;
    private ServicoDeTriagem servico;

    @BeforeEach
    void preparar() {
        chamados = new RepositorioEmMemoria();
        historico = new HistoricoEmMemoria();
        encaminhamento = new AgendadorEspiao();
        servico = new ServicoDeTriagem(chamados, historico, encaminhamento, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    private AberturaDeChamado abertura(CategoriaChamado categoria) {
        return new AberturaDeChamado("Marina Alves", "marina@exemplo.com", "(11) 91234-5678",
                categoria, "Sem sinal de internet desde ontem à noite.");
    }

    @Test
    void abrirGravaRegistraHistoricoEPedeEncaminhamento() {
        Chamado aberto = servico.abrir(abertura(CategoriaChamado.TECNICO));

        assertThat(aberto.status()).isEqualTo(StatusChamado.ABERTO);
        assertThat(aberto.dataAbertura()).isEqualTo(AGORA);
        assertThat(chamados.buscarPorId(aberto.id())).isPresent();
        assertThat(historico.listarPorChamado(aberto.id())).extracting(EventoDeHistorico::tipo)
                .containsExactly(TipoEventoHistorico.ABERTO);
        assertThat(encaminhamento.agendados).extracting(Chamado::id).containsExactly(aberto.id());
    }

    @Test
    void abrirComDadosInvalidosNaoGravaNemEncaminhaNada() {
        var invalida = new AberturaDeChamado("", "x", "1", null, "");

        assertThatThrownBy(() -> servico.abrir(invalida)).isInstanceOf(DadosDeChamadoInvalidosException.class);

        assertThat(chamados.todos()).isEmpty();
        assertThat(historico.eventos).isEmpty();
        assertThat(encaminhamento.agendados).isEmpty();
    }

    @Test
    void fecharAlteraStatusERegistraOMotivo() {
        Chamado aberto = servico.abrir(abertura(CategoriaChamado.FINANCEIRO));

        Chamado fechado = servico.fechar(aberto.id(), "  Fatura corrigida  ");

        assertThat(fechado.status()).isEqualTo(StatusChamado.FECHADO);
        List<EventoDeHistorico> linhaDoTempo = servico.historico(aberto.id());
        assertThat(linhaDoTempo).extracting(EventoDeHistorico::tipo)
                .containsExactly(TipoEventoHistorico.ABERTO, TipoEventoHistorico.FECHADO);
        assertThat(linhaDoTempo.get(1).detalhe()).isEqualTo("Fatura corrigida");
    }

    @Test
    void fecharSemMotivoUsaTextoPadrao() {
        Chamado aberto = servico.abrir(abertura(CategoriaChamado.TECNICO));

        servico.fechar(aberto.id(), null);

        assertThat(servico.historico(aberto.id()).get(1).detalhe()).isEqualTo("Atendimento encerrado");
    }

    @Test
    void fecharDuasVezesFalhaESemDuplicarOHistorico() {
        Chamado aberto = servico.abrir(abertura(CategoriaChamado.TECNICO));
        servico.fechar(aberto.id(), null);

        assertThatThrownBy(() -> servico.fechar(aberto.id(), null)).isInstanceOf(ChamadoJaFechadoException.class);

        assertThat(servico.historico(aberto.id())).extracting(EventoDeHistorico::tipo)
                .containsExactly(TipoEventoHistorico.ABERTO, TipoEventoHistorico.FECHADO);
    }

    @Test
    void fecharChamadoInexistenteFalha() {
        assertThatThrownBy(() -> servico.fechar(UUID.randomUUID(), null))
                .isInstanceOf(ChamadoNaoEncontradoException.class);
    }

    @Test
    void motivoGrandeDemaisEhRecusado() {
        Chamado aberto = servico.abrir(abertura(CategoriaChamado.TECNICO));

        assertThatThrownBy(() -> servico.fechar(aberto.id(), "m".repeat(301)))
                .isInstanceOf(DadosDeChamadoInvalidosException.class);
        assertThat(servico.buscar(aberto.id()).status()).isEqualTo(StatusChamado.ABERTO);
    }

    @Test
    void historicoDeChamadoInexistenteDaNaoEncontrado() {
        assertThatThrownBy(() -> servico.historico(UUID.randomUUID()))
                .isInstanceOf(ChamadoNaoEncontradoException.class);
    }

    @Test
    void listarFiltraPorCategoriaEStatus() {
        Chamado tecnico = servico.abrir(abertura(CategoriaChamado.TECNICO));
        Chamado financeiro = servico.abrir(abertura(CategoriaChamado.FINANCEIRO));
        servico.fechar(financeiro.id(), null);

        assertThat(servico.listar(null, null)).hasSize(2);
        assertThat(servico.listar(CategoriaChamado.TECNICO, null)).extracting(Chamado::id)
                .containsExactly(tecnico.id());
        assertThat(servico.listar(null, StatusChamado.FECHADO)).extracting(Chamado::id)
                .containsExactly(financeiro.id());
        assertThat(servico.listar(CategoriaChamado.TECNICO, StatusChamado.FECHADO)).isEmpty();
    }

    // ------------------------------------------------------------------ adaptadores em memória

    private static class RepositorioEmMemoria implements RepositorioDeChamados {
        private final Map<UUID, Chamado> dados = new LinkedHashMap<>();

        @Override
        public void salvar(Chamado chamado) {
            dados.put(chamado.id(), chamado);
        }

        @Override
        public Optional<Chamado> buscarPorId(UUID id) {
            return Optional.ofNullable(dados.get(id));
        }

        @Override
        public List<Chamado> listar(CategoriaChamado categoria, StatusChamado status) {
            return dados.values().stream()
                    .filter(c -> categoria == null || c.categoria() == categoria)
                    .filter(c -> status == null || c.status() == status)
                    .toList();
        }

        List<Chamado> todos() {
            return new ArrayList<>(dados.values());
        }
    }

    private static class HistoricoEmMemoria implements RepositorioDeHistorico {
        private final List<EventoDeHistorico> eventos = new ArrayList<>();

        @Override
        public void registrar(EventoDeHistorico evento) {
            eventos.add(evento);
        }

        @Override
        public List<EventoDeHistorico> listarPorChamado(UUID chamadoId) {
            return eventos.stream()
                    .filter(e -> e.chamadoId().equals(chamadoId))
                    .sorted(Comparator.comparing(EventoDeHistorico::ocorridoEm))
                    .toList();
        }
    }

    private static class AgendadorEspiao implements AgendadorDeEncaminhamento {
        private final List<Chamado> agendados = new ArrayList<>();

        @Override
        public void agendar(Chamado chamado, Instant agora) {
            agendados.add(chamado);
        }
    }
}
