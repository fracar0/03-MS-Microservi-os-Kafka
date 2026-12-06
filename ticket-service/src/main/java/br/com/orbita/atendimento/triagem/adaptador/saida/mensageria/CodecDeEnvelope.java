package br.com.orbita.atendimento.triagem.adaptador.saida.mensageria;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.stereotype.Component;

/**
 * Transforma o envelope em texto JSON.
 *
 * Usa um ObjectMapper PRÓPRIO, em vez do ObjectMapper da API REST, para que o formato
 * da mensagem não mude por acidente se alguém ajustar a configuração do Jackson do serviço.
 */
@Component
public class CodecDeEnvelope {

    private final ObjectMapper mapeador = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    public String escrever(EnvelopeDeEvento envelope) {
        try {
            return mapeador.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            // Não deveria acontecer com um record simples, mas nunca engolimos o erro.
            throw new IllegalStateException("Não foi possível serializar o envelope " + envelope.eventId(), e);
        }
    }
}
