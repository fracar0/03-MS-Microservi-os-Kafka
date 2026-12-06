package br.com.orbita.atendimento.triagem.dominio;

import java.util.Optional;

/**
 * Telefone brasileiro já normalizado no formato +55DDNNNNNNNNN.
 *
 * Aceita entradas como "(11) 91234-5678", "11912345678", "+55 11 91234-5678"
 * ou fixos como "(11) 3456-7890". Qualquer outra coisa é recusada.
 */
public record Telefone(String valor) {

    public static Optional<Telefone> tentarCriar(String bruto) {
        if (bruto == null || !bruto.matches("[0-9\\s()+\\-]+")) {
            return Optional.empty();
        }

        String digitos = bruto.replaceAll("\\D", "");
        boolean comCodigoDoPais = digitos.startsWith("55") && (digitos.length() == 12 || digitos.length() == 13);
        if (comCodigoDoPais) {
            digitos = digitos.substring(2);
        }

        if (digitos.length() != 10 && digitos.length() != 11) {
            return Optional.empty();
        }

        int ddd = Integer.parseInt(digitos.substring(0, 2));
        if (ddd < 11) {
            return Optional.empty();
        }

        char primeiroDigitoDoNumero = digitos.charAt(2);
        boolean celular = digitos.length() == 11;
        if (celular && primeiroDigitoDoNumero != '9') {
            return Optional.empty();
        }
        boolean fixo = digitos.length() == 10;
        if (fixo && (primeiroDigitoDoNumero < '2' || primeiroDigitoDoNumero > '5')) {
            return Optional.empty();
        }

        return Optional.of(new Telefone("+55" + digitos));
    }
}
