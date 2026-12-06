package br.com.orbita.atendimento.tecnico.servico;

import br.com.orbita.atendimento.tecnico.excecao.Violacao;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras de negócio do diagnóstico técnico, sem nenhuma dependência de Spring.
 *
 * 1. Sem sinal, a velocidade informada só pode ser zero.
 * 2. A velocidade informada não pode passar de 120% da contratada (acima disso o dado é suspeito).
 * 3. Sem sinal, a visita técnica é obrigatória.
 * 4. Havendo visita técnica, o endereço de instalação é obrigatório.
 * 5. Se o campo necessitaVisita não for enviado, ele é calculado, há visita quando não existe
 *    sinal ou quando a velocidade informada é menor que 50% da contratada.
 */
final class RegrasDeDiagnostico {

    static final double TETO_SOBRE_O_CONTRATADO = 1.20;
    static final double LIMITE_DE_LENTIDAO = 0.50;

    private RegrasDeDiagnostico() {
    }

    record Avaliacao(boolean necessitaVisita, List<Violacao> violacoes) {
        boolean valida() {
            return violacoes.isEmpty();
        }
    }

    static Avaliacao avaliar(int velocidadeContratada, int velocidadeInformada, boolean possuiSinal,
                             Boolean necessitaVisitaInformada, String enderecoInstalacao) {
        List<Violacao> violacoes = new ArrayList<>();

        if (!possuiSinal && velocidadeInformada > 0) {
            violacoes.add(new Violacao("velocidadeInformada",
                    "deve ser 0 quando o cliente informa que não possui sinal"));
        }
        if (velocidadeInformada > velocidadeContratada * TETO_SOBRE_O_CONTRATADO) {
            violacoes.add(new Violacao("velocidadeInformada",
                    "não pode exceder a velocidade contratada em mais de 20%"));
        }

        boolean necessitaVisita;
        if (necessitaVisitaInformada == null) {
            necessitaVisita = !possuiSinal || velocidadeInformada < velocidadeContratada * LIMITE_DE_LENTIDAO;
        } else {
            necessitaVisita = necessitaVisitaInformada;
            if (!possuiSinal && !necessitaVisita) {
                violacoes.add(new Violacao("necessitaVisita",
                        "deve ser true quando o cliente não possui sinal"));
            }
        }

        boolean semEndereco = enderecoInstalacao == null || enderecoInstalacao.isBlank();
        if (necessitaVisita && semEndereco) {
            violacoes.add(new Violacao("enderecoInstalacao",
                    "é obrigatório quando há necessidade de visita técnica"));
        }

        return new Avaliacao(necessitaVisita, violacoes);
    }
}
