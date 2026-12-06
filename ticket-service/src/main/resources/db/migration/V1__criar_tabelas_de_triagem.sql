-- Esquema do banco exclusivo do ticket-service.

CREATE TABLE chamado (
    id            UUID                        PRIMARY KEY,
    nome_cliente  VARCHAR(120)                NOT NULL,
    email         VARCHAR(254)                NOT NULL,
    telefone      VARCHAR(20)                 NOT NULL,
    categoria     VARCHAR(20)                 NOT NULL,
    descricao     VARCHAR(1000)               NOT NULL,
    status        VARCHAR(20)                 NOT NULL,
    data_abertura TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_chamado_status_categoria ON chamado (status, categoria);

-- Linha do tempo de cada chamado (ABERTO, ENCAMINHADO, FECHADO).
CREATE TABLE historico_chamado (
    id          UUID                        PRIMARY KEY,
    chamado_id  UUID                        NOT NULL,
    tipo        VARCHAR(20)                 NOT NULL,
    detalhe     VARCHAR(300),
    ocorrido_em TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_historico_chamado FOREIGN KEY (chamado_id) REFERENCES chamado (id)
);

CREATE INDEX idx_historico_por_chamado ON historico_chamado (chamado_id, ocorrido_em);

-- Caixa de saída (outbox). A mensagem nasce na MESMA transação do chamado
-- e só depois é entregue ao Kafka pelo relay.
CREATE TABLE saida_evento (
    id           UUID                        PRIMARY KEY,
    chamado_id   UUID                        NOT NULL,
    topico       VARCHAR(100)                NOT NULL,
    chave        VARCHAR(64)                 NOT NULL,
    tipo_evento  VARCHAR(60)                 NOT NULL,
    corpo        VARCHAR(4000)               NOT NULL,
    criado_em    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    publicado_em TIMESTAMP(6) WITH TIME ZONE,
    tentativas   INTEGER                     NOT NULL DEFAULT 0,
    ultimo_erro  VARCHAR(500)
);

CREATE INDEX idx_saida_pendentes ON saida_evento (publicado_em, criado_em);
