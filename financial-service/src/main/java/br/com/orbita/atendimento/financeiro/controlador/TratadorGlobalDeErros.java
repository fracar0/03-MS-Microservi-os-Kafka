package br.com.orbita.atendimento.financeiro.controlador;

import br.com.orbita.atendimento.financeiro.dto.RespostaDeErro;
import br.com.orbita.atendimento.financeiro.excecao.ChamadoFinanceiroNaoEncontradoException;
import br.com.orbita.atendimento.financeiro.excecao.CobrancaInvalidaException;
import br.com.orbita.atendimento.financeiro.excecao.Violacao;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Traduz cada exceção para um status HTTP e para o formato RespostaDeErro. */
@RestControllerAdvice
class TratadorGlobalDeErros {

    private static final Logger log = LoggerFactory.getLogger(TratadorGlobalDeErros.class);

    private final Clock relogio;

    TratadorGlobalDeErros(Clock relogio) {
        this.relogio = relogio;
    }

    @ExceptionHandler(ChamadoFinanceiroNaoEncontradoException.class)
    ResponseEntity<RespostaDeErro> naoEncontrado(ChamadoFinanceiroNaoEncontradoException ex, HttpServletRequest req) {
        return resposta(HttpStatus.NOT_FOUND, "CHAMADO_FINANCEIRO_NAO_ENCONTRADO", ex.getMessage(), req, List.of());
    }

    /** Falha de formato nos campos (Bean Validation). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<RespostaDeErro> camposInvalidos(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<Violacao> violacoes = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new Violacao(e.getField(), e.getDefaultMessage()))
                .toList();
        return resposta(HttpStatus.BAD_REQUEST, "VALIDACAO_FALHOU",
                "Os dados informados são inválidos", req, violacoes);
    }

    /** Falha de regra de negócio (combinação incoerente de campos). */
    @ExceptionHandler(CobrancaInvalidaException.class)
    ResponseEntity<RespostaDeErro> cobrancaInvalida(CobrancaInvalidaException ex, HttpServletRequest req) {
        return resposta(HttpStatus.BAD_REQUEST, "COBRANCA_INCONSISTENTE", ex.getMessage(), req, ex.violacoes());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<RespostaDeErro> corpoIlegivel(HttpMessageNotReadableException ex, HttpServletRequest req) {
        if (ex.getCause() instanceof InvalidFormatException formato) {
            String campo = formato.getPath().isEmpty() ? "corpo"
                    : formato.getPath().get(formato.getPath().size() - 1).getFieldName();
            String problema;
            if (formato.getTargetType() != null && formato.getTargetType().isEnum()) {
                String aceitos = Arrays.stream(formato.getTargetType().getEnumConstants())
                        .map(Object::toString).collect(Collectors.joining(", "));
                problema = "valor inválido, os valores aceitos são " + aceitos;
            } else if (java.time.LocalDate.class.equals(formato.getTargetType())) {
                problema = "o valor '" + formato.getValue() + "' não é uma data válida, use o formato yyyy-MM-dd";
            } else {
                problema = "o valor '" + formato.getValue() + "' não tem o tipo esperado";
            }
            return resposta(HttpStatus.BAD_REQUEST, "CORPO_ILEGIVEL",
                    "Há um valor inválido no corpo da requisição", req, List.of(new Violacao(campo, problema)));
        }
        return resposta(HttpStatus.BAD_REQUEST, "CORPO_ILEGIVEL",
                "O corpo da requisição está ausente ou não é um JSON válido", req, List.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<RespostaDeErro> parametroInvalido(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        return resposta(HttpStatus.BAD_REQUEST, "PARAMETRO_INVALIDO",
                "O parâmetro '" + ex.getName() + "' tem um valor inválido", req,
                List.of(new Violacao(ex.getName(), "valor '" + ex.getValue() + "' não é aceito")));
    }

    /** Dois PUTs simultâneos no mesmo chamado, o segundo precisa reler e tentar de novo. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<RespostaDeErro> conflitoDeVersao(ObjectOptimisticLockingFailureException ex, HttpServletRequest req) {
        return resposta(HttpStatus.CONFLICT, "CONFLITO_DE_VERSAO",
                "O chamado foi alterado por outra requisição ao mesmo tempo, consulte-o novamente e repita a atualização",
                req, List.of());
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class})
    ResponseEntity<RespostaDeErro> bancoIndisponivel(Exception ex, HttpServletRequest req) {
        log.error("Banco de dados indisponível", ex);
        return resposta(HttpStatus.SERVICE_UNAVAILABLE, "BANCO_INDISPONIVEL",
                "O serviço está temporariamente indisponível, tente novamente em instantes", req, List.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<RespostaDeErro> recursoInexistente(NoResourceFoundException ex, HttpServletRequest req) {
        return resposta(HttpStatus.NOT_FOUND, "RECURSO_INEXISTENTE", "Esse endereço não existe", req, List.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<RespostaDeErro> metodoNaoSuportado(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return resposta(HttpStatus.METHOD_NOT_ALLOWED, "METODO_NAO_SUPORTADO", ex.getMessage(), req, List.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<RespostaDeErro> tipoNaoSuportado(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        return resposta(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "TIPO_DE_CONTEUDO_NAO_SUPORTADO",
                "Envie o corpo como application/json", req, List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<RespostaDeErro> inesperado(Exception ex, HttpServletRequest req) {
        log.error("Erro inesperado em {}", req.getRequestURI(), ex);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO", "Ocorreu um erro inesperado", req, List.of());
    }

    private ResponseEntity<RespostaDeErro> resposta(HttpStatus status, String codigo, String mensagem,
                                                    HttpServletRequest req, List<Violacao> violacoes) {
        var corpo = new RespostaDeErro(relogio.instant(), status.value(), codigo, mensagem,
                req.getRequestURI(), violacoes);
        return ResponseEntity.status(status).body(corpo);
    }
}
