package br.com.orbita.atendimento.triagem.dominio;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Agregado central da triagem. Aqui moram as regras que valem independentemente
 * de HTTP, banco ou Kafka.
 */
public final class Chamado {

    private static final Pattern FORMATO_DE_EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public static final int NOME_MINIMO = 3;
    public static final int NOME_MAXIMO = 120;
    public static final int DESCRICAO_MINIMA = 10;
    public static final int DESCRICAO_MAXIMA = 1000;
    public static final int EMAIL_MAXIMO = 254;

    private final UUID id;
    private final String nomeCliente;
    private final String email;
    private final Telefone telefone;
    private final CategoriaChamado categoria;
    private final String descricao;
    private final Instant dataAbertura;
    private StatusChamado status;

    private Chamado(UUID id, String nomeCliente, String email, Telefone telefone,
                    CategoriaChamado categoria, String descricao, StatusChamado status, Instant dataAbertura) {
        this.id = id;
        this.nomeCliente = nomeCliente;
        this.email = email;
        this.telefone = telefone;
        this.categoria = categoria;
        this.descricao = descricao;
        this.status = status;
        this.dataAbertura = dataAbertura;
    }

    /** Abre um chamado novo, validando tudo e acusando todos os problemas de uma só vez. */
    public static Chamado abrir(UUID id, Instant agora, String nomeCliente, String email,
                                String telefone, CategoriaChamado categoria, String descricao) {
        List<Violacao> violacoes = new ArrayList<>();

        String nomeLimpo = nomeCliente == null ? null : nomeCliente.trim();
        if (nomeLimpo == null || nomeLimpo.isEmpty()) {
            violacoes.add(new Violacao("nomeCliente", "é obrigatório"));
        } else if (nomeLimpo.length() < NOME_MINIMO || nomeLimpo.length() > NOME_MAXIMO) {
            violacoes.add(new Violacao("nomeCliente",
                    "deve ter entre " + NOME_MINIMO + " e " + NOME_MAXIMO + " caracteres"));
        }

        String emailLimpo = email == null ? null : email.trim().toLowerCase();
        if (emailLimpo == null || emailLimpo.isEmpty()) {
            violacoes.add(new Violacao("email", "é obrigatório"));
        } else if (emailLimpo.length() > EMAIL_MAXIMO || !FORMATO_DE_EMAIL.matcher(emailLimpo).matches()) {
            violacoes.add(new Violacao("email", "não tem um formato de e-mail válido"));
        }

        Telefone telefoneNormalizado = null;
        if (telefone == null || telefone.isBlank()) {
            violacoes.add(new Violacao("telefone", "é obrigatório"));
        } else {
            telefoneNormalizado = Telefone.tentarCriar(telefone).orElse(null);
            if (telefoneNormalizado == null) {
                violacoes.add(new Violacao("telefone",
                        "deve ser um telefone brasileiro válido com DDD, por exemplo (11) 91234-5678"));
            }
        }

        if (categoria == null) {
            violacoes.add(new Violacao("categoria", "é obrigatória (TECNICO ou FINANCEIRO)"));
        }

        String descricaoLimpa = descricao == null ? null : descricao.trim();
        if (descricaoLimpa == null || descricaoLimpa.isEmpty()) {
            violacoes.add(new Violacao("descricao", "é obrigatória"));
        } else if (descricaoLimpa.length() < DESCRICAO_MINIMA || descricaoLimpa.length() > DESCRICAO_MAXIMA) {
            violacoes.add(new Violacao("descricao",
                    "deve ter entre " + DESCRICAO_MINIMA + " e " + DESCRICAO_MAXIMA + " caracteres"));
        }

        if (!violacoes.isEmpty()) {
            throw new DadosDeChamadoInvalidosException(violacoes);
        }

        return new Chamado(id, nomeLimpo, emailLimpo, telefoneNormalizado, categoria,
                descricaoLimpa, StatusChamado.ABERTO, agora);
    }

    /** Recria um chamado já existente a partir do que foi guardado (sem revalidar). */
    public static Chamado reconstituir(UUID id, String nomeCliente, String email, String telefone,
                                       CategoriaChamado categoria, String descricao,
                                       StatusChamado status, Instant dataAbertura) {
        return new Chamado(id, nomeCliente, email, new Telefone(telefone), categoria, descricao, status, dataAbertura);
    }

    /** Encerra o atendimento. Só pode acontecer uma vez. */
    public void fechar() {
        if (status == StatusChamado.FECHADO) {
            throw new ChamadoJaFechadoException(id);
        }
        status = StatusChamado.FECHADO;
    }

    public UUID id() {
        return id;
    }

    public String nomeCliente() {
        return nomeCliente;
    }

    public String email() {
        return email;
    }

    public Telefone telefone() {
        return telefone;
    }

    public CategoriaChamado categoria() {
        return categoria;
    }

    public String descricao() {
        return descricao;
    }

    public StatusChamado status() {
        return status;
    }

    public Instant dataAbertura() {
        return dataAbertura;
    }
}
