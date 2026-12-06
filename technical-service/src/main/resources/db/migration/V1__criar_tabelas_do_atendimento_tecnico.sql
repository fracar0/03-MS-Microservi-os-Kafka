-- Esquema do banco exclusivo do technical-service.

CREATE TABLE chamado_tecnico (
    id                    UUID                        PRIMARY KEY,
    nome_cliente          VARCHAR(120)                NOT NULL,
    descricao             VARCHAR(1000)               NOT NULL,
    tipo_conexao          VARCHAR(10),
    velocidade_contratada INTEGER,
    velocidade_informada  INTEGER,
    possui_sinal          BOOLEAN,
    endereco_instalacao   VARCHAR(200),
    necessita_visita      BOOLEAN,
    recebido_em           TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    atualizado_em         TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    versao                BIGINT                      NOT NULL
);

CREATE INDEX idx_chamado_tecnico_visita ON chamado_tecnico (necessita_visita);

-- Controle de idempotência. Cada evento do Kafka só pode ser aplicado uma vez.
CREATE TABLE evento_processado (
    event_id      UUID                        PRIMARY KEY,
    processado_em TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
