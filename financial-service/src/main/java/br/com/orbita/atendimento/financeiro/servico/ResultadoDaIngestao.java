package br.com.orbita.atendimento.financeiro.servico;

public enum ResultadoDaIngestao {
    /** O chamado ainda não existia e foi criado. */
    CRIADO,
    /** O mesmo evento (mesmo eventId) já tinha sido aplicado, nada foi feito. */
    EVENTO_DUPLICADO,
    /** Evento novo, mas o chamado já existia, os dados atuais foram preservados. */
    CHAMADO_JA_EXISTENTE
}
