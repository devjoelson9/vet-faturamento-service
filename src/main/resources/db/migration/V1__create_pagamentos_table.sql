CREATE TABLE pagamento (
    id BIGSERIAL PRIMARY KEY,
    atendimento_id BIGINT NOT NULL,
    agendamento_id BIGINT,
    valor_total NUMERIC(10,2) NOT NULL CHECK (valor_total >= 0),
    data_hora TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(20) NOT NULL,            -- valores definidos no enum da aplicação
    forma_pagamento VARCHAR(30) NOT NULL,
    criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em TIMESTAMP,
    deletado_em TIMESTAMP
);

CREATE INDEX idx_pagamento_atendimento ON pagamento (atendimento_id) WHERE deletado_em IS NULL;
CREATE INDEX idx_pagamento_agendamento ON pagamento (agendamento_id) WHERE deletado_em IS NULL;