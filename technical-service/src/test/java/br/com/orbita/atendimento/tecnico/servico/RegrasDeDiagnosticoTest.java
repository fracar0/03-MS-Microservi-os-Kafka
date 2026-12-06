package br.com.orbita.atendimento.tecnico.servico;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.orbita.atendimento.tecnico.excecao.Violacao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RegrasDeDiagnosticoTest {

    private static final String ENDERECO = "Rua das Acácias, 120";

    @Test
    void conexaoSaudavelNaoPrecisaDeVisita() {
        var r = RegrasDeDiagnostico.avaliar(500, 480, true, null, null);

        assertThat(r.valida()).isTrue();
        assertThat(r.necessitaVisita()).isFalse();
    }

    @Test
    void velocidadeMuitoBaixaGeraVisitaAutomaticamente() {
        var r = RegrasDeDiagnostico.avaliar(500, 100, true, null, ENDERECO);

        assertThat(r.valida()).isTrue();
        assertThat(r.necessitaVisita()).isTrue();
    }

    @Test
    void exatamenteMetadeDaVelocidadeAindaNaoGeraVisita() {
        var r = RegrasDeDiagnostico.avaliar(500, 250, true, null, null);

        assertThat(r.valida()).isTrue();
        assertThat(r.necessitaVisita()).isFalse();
    }

    @Test
    void semSinalGeraVisitaAutomaticamente() {
        var r = RegrasDeDiagnostico.avaliar(500, 0, false, null, ENDERECO);

        assertThat(r.valida()).isTrue();
        assertThat(r.necessitaVisita()).isTrue();
    }

    @Test
    void visitaCalculadaSemEnderecoEhRecusada() {
        var r = RegrasDeDiagnostico.avaliar(500, 0, false, null, "  ");

        assertThat(r.violacoes()).extracting(Violacao::campo).containsExactly("enderecoInstalacao");
    }

    @Test
    void semSinalExigeVelocidadeInformadaZero() {
        var r = RegrasDeDiagnostico.avaliar(500, 10, false, null, ENDERECO);

        assertThat(r.violacoes()).extracting(Violacao::campo).containsExactly("velocidadeInformada");
    }

    @Test
    void semSinalNaoAceitaVisitaFalseExplicita() {
        var r = RegrasDeDiagnostico.avaliar(500, 0, false, false, ENDERECO);

        assertThat(r.violacoes()).extracting(Violacao::campo).containsExactly("necessitaVisita");
    }

    @ParameterizedTest(name = "contratada {0} e informada {1} resulta em valida={2}")
    @CsvSource({
            "500,600,true",
            "500,601,false",
            "100,120,true",
            "100,121,false"
    })
    void aVelocidadeInformadaTemTetoDe120PorCentoDaContratada(int contratada, int informada, boolean esperadaValida) {
        var r = RegrasDeDiagnostico.avaliar(contratada, informada, true, false, null);

        assertThat(r.valida()).isEqualTo(esperadaValida);
    }

    @Test
    void visitaExplicitaTrueTambemExigeEndereco() {
        var r = RegrasDeDiagnostico.avaliar(500, 480, true, true, null);

        assertThat(r.violacoes()).extracting(Violacao::campo).containsExactly("enderecoInstalacao");
    }

    @Test
    void visitaExplicitaFalseValeQuandoHaSinalEVelocidadeBaixa() {
        var r = RegrasDeDiagnostico.avaliar(500, 100, true, false, null);

        assertThat(r.valida()).isTrue();
        assertThat(r.necessitaVisita()).isFalse();
    }
}
