-- Módulo audit: log imutável (AUD-02 · RNF016 · D08).
-- A V202610051704 já bloqueia UPDATE e DELETE linha a linha com o gatilho tg_audit_log_immutable.
-- Esta migration fecha o que faltava:
--   1. TRUNCATE não dispara gatilho de linha: um gatilho de comando o recusa também.
--   2. O usuário do back (dono da tabela, que roda o Flyway) perde UPDATE, DELETE e TRUNCATE no log.
--      O PostgreSQL confere a permissão antes do gatilho, então a aplicação recebe "permissão negada";
--      o gatilho continua valendo para quem tiver a permissão (ex.: superusuário em manutenção).

CREATE TRIGGER tg_audit_log_no_truncate
    BEFORE TRUNCATE ON audit_log
    FOR EACH STATEMENT EXECUTE FUNCTION audit_log_block_changes();

REVOKE UPDATE, DELETE, TRUNCATE ON audit_log FROM PUBLIC, CURRENT_USER;
