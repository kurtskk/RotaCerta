-- Migração inicial do banco de dados para a integração RotaCerta
-- Execute este script no PostgreSQL antes de iniciar a aplicação (ou via Flyway)

CREATE TABLE IF NOT EXISTS entregas (
    codigo_rastreio VARCHAR(50) PRIMARY KEY,
    nota_fiscal VARCHAR(50),
    pedido_cliente VARCHAR(50),
    destinatario_nome VARCHAR(200),
    destinatario_cidade VARCHAR(100),
    destinatario_uf VARCHAR(2),
    origem_cidade VARCHAR(100),
    origem_uf VARCHAR(2),
    peso_kg NUMERIC(10,3),
    volumes INTEGER,
    valor_mercadoria NUMERIC(12,2),
    valor_frete NUMERIC(12,2),
    status VARCHAR(50) NOT NULL,
    previsao_entrega DATE,
    entregue_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ,
    atualizado_em TIMESTAMPTZ,
    canal_venda VARCHAR(50),
    ultima_ocorrencia_tipo VARCHAR(50),
    ultima_ocorrencia_descricao VARCHAR(500),
    ultima_ocorrencia_local VARCHAR(200),
    ultima_ocorrencia_ocorrido_em TIMESTAMPTZ,
    sincronizado_em TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS ocorrencias (
    id BIGSERIAL PRIMARY KEY,
    entrega_codigo_rastreio VARCHAR(50) NOT NULL,
    tipo VARCHAR(50) NOT NULL,
    descricao VARCHAR(1000),
    local VARCHAR(200),
    ocorrido_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_ocorrencia_entrega
        FOREIGN KEY (entrega_codigo_rastreio)
        REFERENCES entregas(codigo_rastreio)
        ON DELETE CASCADE,
    CONSTRAINT uk_ocorrencia_dedup
        UNIQUE (entrega_codigo_rastreio, tipo, descricao, ocorrido_em)
);

-- Índices para consultas frequentes
CREATE INDEX IF NOT EXISTS idx_entregas_status ON entregas(status);
CREATE INDEX IF NOT EXISTS idx_entregas_atualizado_em ON entregas(atualizado_em);
CREATE INDEX IF NOT EXISTS idx_entregas_destinatario_nome ON entregas(destinatario_nome);
CREATE INDEX IF NOT EXISTS idx_entregas_nota_fiscal ON entregas(nota_fiscal);
CREATE INDEX IF NOT EXISTS idx_entregas_pedido_cliente ON entregas(pedido_cliente);
CREATE INDEX IF NOT EXISTS idx_ocorrencias_entrega ON ocorrencias(entrega_codigo_rastreio);
CREATE INDEX IF NOT EXISTS idx_ocorrencias_ocorrido_em ON ocorrencias(ocorrido_em);

-- Comentários para documentação
COMMENT ON TABLE entregas IS 'Entregas do portal RotaCerta. codigo_rastreio é a chave única (restrição de unicidade do desafio).';
COMMENT ON TABLE ocorrencias IS 'Ocorrências de entregas. Histórico preservado integralmente (append-only). Dedup por chave composta.';
COMMENT ON COLUMN entregas.sincronizado_em IS 'Data de sincronização LOCAL. Distinta de atualizado_em (informada pelo portal).';
COMMENT ON COLUMN entregas.atualizado_em IS 'Data de última atualização informada pelo portal RotaCerta.';
COMMENT ON COLUMN ocorrencias.id IS 'Identificador auto-incremento local. O portal não fornece ID próprio para ocorrências.';
