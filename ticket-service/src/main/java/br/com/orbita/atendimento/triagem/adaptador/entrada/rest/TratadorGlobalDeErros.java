package br.com.orbita.atendimento.triagem.adaptador.entrada.rest;

import br.com.orbita.atendimento.triagem.dominio.ChamadoJaFechadoException;
import br.com.orbita.atendimento.triagem.dominio.ChamadoNaoEncontradoException;
import br.com.orbita.atendimento.triagem.dominio.DadosDeChamadoInvalidosException;
import br.com.orbita.atendimento.triagem.dominio.Violacao;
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
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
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

    @ExceptionHandler(DadosDeChamadoInvalidosException.class)
    ResponseEntity<RespostaDeErro> dadosInvalidos(DadosDeChamadoInvalidosException ex, HttpServletRequest req) {
        return resposta(HttpStatus.BAD_REQUEST, "VALIDACAO_FALHOU", ex.getMessage(), req, ex.violacoes());
    }

    @ExceptionHandler(ChamadoNaoEncontradoException.class)
    ResponseEntity<RespostaDeErro> naoEncontrado(ChamadoNaoEncontradoException ex, HttpServletRequest req) {
        return resposta(HttpStatus.NOT_FOUND, "CHAMADO_NAO_ENCONTRADO", ex.getMessage(), req, List.of());
    }

    @ExceptionHandler(ChamadoJaFechadoException.class)
    ResponseEntity<RespostaDeErro> jaFechado(ChamadoJaFechadoException ex, HttpServletRequest req) {
        return resposta(HttpStatus.CONFLICT, "CHAMADO_JA_FECHADO", ex.getMessage(), req, List.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<RespostaDeErro> corpoIlegivel(HttpMessageNotReadableException ex, HttpServletRequest req) {
        if (ex.getCause() instanceof InvalidFormatException formato
                && formato.getTargetType() != null && formato.getTargetType().isEnum()) {
            String campo = formato.getPath().isEmpty() ? "corpo"
                    : formato.getPath().get(formato.getPath().size() - 1).getFieldName();
            String aceitos = Arrays.stream(formato.getTargetType().getEnumConstants())
                    .map(Object::toString).collect(Collectors.joining(", "));
            return resposta(HttpStatus.BAD_REQUEST, "CORPO_ILEGIVEL",
                    "Há um valor inválido no corpo da requisição", req,
                    List.of(new Violacao(campo, "valor inválido, os valores aceitos são " + aceitos)));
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
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO",
                "Ocorreu um erro inesperado", req, List.of());
    }

    private ResponseEntity<RespostaDeErro> resposta(HttpStatus status, String codigo, String mensagem,
                                                    HttpServletRequest req, List<Violacao> violacoes) {
        var corpo = new RespostaDeErro(relogio.instant(), status.value(), codigo, mensagem,
                req.getRequestURI(), violacoes);
        return ResponseEntity.status(status).body(corpo);
    }
}
