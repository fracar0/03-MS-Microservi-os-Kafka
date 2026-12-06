package br.com.orbita.atendimento.triagem.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TelefoneTest {

    @ParameterizedTest(name = "\"{0}\" vira {1}")
    @CsvSource(delimiter = '|', value = {
            "(11) 91234-5678|+5511912345678",
            "11912345678|+5511912345678",
            "+55 11 91234-5678|+5511912345678",
            "5511912345678|+5511912345678",
            "(11) 3456-7890|+551134567890",
            "21 98765-4321|+5521987654321"
    })
    void normalizaTelefonesValidos(String entrada, String esperado) {
        assertThat(Telefone.tentarCriar(entrada)).hasValueSatisfying(t -> assertThat(t.valor()).isEqualTo(esperado));
    }

    @ParameterizedTest(name = "\"{0}\" é recusado")
    @ValueSource(strings = {
            "",
            "abc",
            "123",
            "(11) 81234-5678",
            "(11) 6123-4567",
            "(05) 91234-5678",
            "11 9123-45678x",
            "+1 11912345678"
    })
    void recusaTelefonesInvalidos(String entrada) {
        assertThat(Telefone.tentarCriar(entrada)).isEmpty();
    }

    @org.junit.jupiter.api.Test
    void recusaNulo() {
        assertThat(Telefone.tentarCriar(null)).isEmpty();
    }
}
