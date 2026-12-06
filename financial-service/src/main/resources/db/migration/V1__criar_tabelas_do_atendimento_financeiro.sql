-- Esquema do banco exclusivo do financial-service.

CREATE TABLE chamado_financeiro (
    id               UUID                        PRIMARY KEY,
    nome_cliente     VARCHAR(120)                NOT NULL,
    descricao        VARCHAR(1000)               NOT NULL,
    numero_fatura    VARCHAR(30),
    valor_fatura     DECIMAL(12, 2),
    data_vencimento  DATE,
    data_pagamento   DATE,
    forma_pagamento  VARCHAR(10),
    recebido_em      TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    atualizado_em    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    versao           BIGINT                      NOT NULL
);

CREATE INDEX idx_chamado_financeiro_pagamento ON chamado_financeiro (data_pagamento);

-- Controle de idempotência. Cada evento do Kafka só pode ser aplicado uma vez.
CREATE TABLE evento_processado (
    event_id      UUID                        PRIMARY KEY,
    processado_em TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
