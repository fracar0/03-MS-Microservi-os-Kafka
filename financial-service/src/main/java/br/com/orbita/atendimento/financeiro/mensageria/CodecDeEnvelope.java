package br.com.orbita.atendimento.financeiro.mensageria;

import br.com.orbita.atendimento.financeiro.excecao.EnvelopeInvalidoException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.stereotype.Component;

/**
 * Lê o texto JSON de uma mensagem e devolve o envelope.
 *
 * Campos desconhecidos são ignorados, assim o produtor pode ganhar campos novos
 * sem derrubar este consumidor.
 */
@Component
public class CodecDeEnvelope {

    private final ObjectMapper mapeador = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public EnvelopeDeEvento ler(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new EnvelopeInvalidoException("A mensagem chegou vazia");
        }
        try {
            EnvelopeDeEvento envelope = mapeador.readValue(texto, EnvelopeDeEvento.class);
            if (envelope == null) {
                throw new EnvelopeInvalidoException("A mensagem não contém um envelope");
            }
            return envelope;
        } catch (JsonProcessingException e) {
            throw new EnvelopeInvalidoException("A mensagem não é um JSON válido para o contrato esperado", e);
        }
    }
}
