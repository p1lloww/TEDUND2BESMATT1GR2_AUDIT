-- Módulo audit (Auditoria): logs gravados a partir de eventos dos outros módulos.
-- GES-05 · RNF026 · D08 · D16 · D21 · RF021.
-- O usuário e a entidade afetada são só ids, sem FK (D16): o log sobrevive a qualquer cadastro.

CREATE TABLE audit_log (
                           id               uuid         NOT NULL,
                           occurred_at      timestamptz  NOT NULL,
                           actor_account_id uuid,                                       -- vazio em tentativa de login sem conta
                           actor_login      varchar(254),
                           operation_type   varchar(20)  NOT NULL,
                           entity_type      varchar(100) NOT NULL,
                           entity_id        uuid,
                           previous_values  jsonb,
                           new_values       jsonb,
                           CONSTRAINT pk_audit_log PRIMARY KEY (id),
                           CONSTRAINT ck_audit_log_operation_type
                               CHECK (operation_type IN ('AUTHENTICATION', 'CREATE', 'UPDATE', 'DEACTIVATE', 'APPROVE', 'REJECT'))
);
CREATE INDEX ix_audit_log_occurred_at ON audit_log (occurred_at);
CREATE INDEX ix_audit_log_actor_account_id ON audit_log (actor_account_id);
CREATE INDEX ix_audit_log_entity ON audit_log (entity_type, entity_id);

-- Logs não podem ser alterados nem excluídos pela aplicação (D08).
CREATE FUNCTION audit_log_block_changes() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'audit_log é somente de inclusão: % não é permitido', TG_OP;
END;
$$;

CREATE TRIGGER tg_audit_log_immutable
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION audit_log_block_changes();