package br.com.orbita.atendimento.triagem.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChamadoTest {

    private static final Instant AGORA = Instant.parse("2026-12-06T15:00:00Z");

    private Chamado chamadoValido() {
        return Chamado.abrir(UUID.randomUUID(), AGORA, "  Marina Alves  ", "  MARINA@Exemplo.com ",
                "(11) 91234-5678", CategoriaChamado.TECNICO, "  Sem sinal desde ontem à noite.  ");
    }

    @Test
    void abreChamadoLimpandoENormalizandoOsDados() {
        Chamado c = chamadoValido();

        assertThat(c.nomeCliente()).isEqualTo("Marina Alves");
        assertThat(c.email()).isEqualTo("marina@exemplo.com");
        assertThat(c.telefone().valor()).isEqualTo("+5511912345678");
        assertThat(c.descricao()).isEqualTo("Sem sinal desde ontem à noite.");
        assertThat(c.status()).isEqualTo(StatusChamado.ABERTO);
        assertThat(c.dataAbertura()).isEqualTo(AGORA);
    }

    @Test
    void acusaTodosOsProblemasDeUmaVez() {
        assertThatThrownBy(() -> Chamado.abrir(UUID.randomUUID(), AGORA, null, null, null, null, null))
                .isInstanceOfSatisfying(DadosDeChamadoInvalidosException.class, ex ->
                        assertThat(ex.violacoes()).extracting(Violacao::campo)
                                .containsExactlyInAnyOrder("nomeCliente", "email", "telefone", "categoria", "descricao"));
    }

    @Test
    void recusaNomeCurtoEmailMalFormadoETelefoneInvalido() {
        assertThatThrownBy(() -> Chamado.abrir(UUID.randomUUID(), AGORA, "Al", "sem-arroba", "123",
                CategoriaChamado.FINANCEIRO, "Descrição longa o bastante"))
                .isInstanceOfSatisfying(DadosDeChamadoInvalidosException.class, ex ->
                        assertThat(ex.violacoes()).extracting(Violacao::campo)
                                .containsExactlyInAnyOrder("nomeCliente", "email", "telefone"));
    }

    @Test
    void recusaDescricaoCurtaDemais() {
        assertThatThrownBy(() -> Chamado.abrir(UUID.randomUUID(), AGORA, "Marina Alves", "m@exemplo.com",
                "(11) 91234-5678", CategoriaChamado.TECNICO, "curta"))
                .isInstanceOfSatisfying(DadosDeChamadoInvalidosException.class, ex ->
                        assertThat(ex.violacoes()).extracting(Violacao::campo).containsExactly("descricao"));
    }

    @Test
    void recusaDescricaoGrandeDemais() {
        String enorme = "x".repeat(Chamado.DESCRICAO_MAXIMA + 1);
        assertThatThrownBy(() -> Chamado.abrir(UUID.randomUUID(), AGORA, "Marina Alves", "m@exemplo.com",
                "(11) 91234-5678", CategoriaChamado.TECNICO, enorme))
                .isInstanceOf(DadosDeChamadoInvalidosException.class);
    }

    @Test
    void fechaUmaUnicaVez() {
        Chamado c = chamadoValido();

        c.fechar();
        assertThat(c.status()).isEqualTo(StatusChamado.FECHADO);

        assertThatThrownBy(c::fechar).isInstanceOf(ChamadoJaFechadoException.class);
    }
}
