# SCEA — audit-service (Auditoria)

Parte da 2ª unidade do TED de Arquitetura de Software (UCSal, GR2): o SCEA (Sistema de Controle de Espaços
Acadêmicos) passa de monólito modular a microsserviços com composição por orquestração. Visão geral, portas e
os outros repositórios: [TEDUND2BESMATT1GR2_ORCHESTRATOR](https://github.com/p1lloww/TEDUND2BESMATT1GR2_ORCHESTRATOR).

> **Subir o sistema inteiro** (os 8 projetos, a infraestrutura e o front, com um comando): veja o
> [guia de execução](https://github.com/p1lloww/TEDUND2BESMATT1GR2_ORCHESTRATOR/blob/main/docs/GUIA_EXECUCAO.md).

Este serviço é o módulo **Auditoria** do monólito: guarda o log de todas as operações do sistema (RF021, D08)
e o devolve ao administrador. O log só cresce: o banco recusa UPDATE, DELETE e TRUNCATE na tabela.

```
 academic, identity, spaces, requests ──outbox──▶ RabbitMQ ──fila audit.events──▶ audit-service (AUD-02)
 gateway ──lb://audit-service── GET /audit-logs (AUD-03) ──▶ audit-service :8085
                                                                 │
                                                                 ├─▶ PostgreSQL próprio :5437 (scea_audit)
                                                                 └─ registra-se no discovery :8761 como audit-service
```

## Contrato do evento de auditoria (AUD-02)

Os serviços (pela outbox: EST-06, IDA-05, ESP-05, SOL-05) publicam cada evento assim:

| O quê | Valor |
|---|---|
| Exchange | `scea.audit`, tipo **topic**, durável (o audit-service declara ao subir) |
| Chave de roteamento | `<serviço>.<Entidade>`, ex.: `academic.Professor`, `identity.UserAccount` |
| Fila | `audit.events`, durável, ligada com `#` (todos os eventos) |
| Descarte | `audit.events.dlq`: mensagem que nunca vira log (JSON quebrado, campo obrigatório faltando) |
| Corpo | JSON, `content_type: application/json`, entrega persistente |

```json
{
  "eventId": "6f1c…",                 // obrigatório; único: o mesmo evento entregue duas vezes vira UM log
  "source": "academic-service",
  "userId": "3b8f…",                  // a conta que fez; null em login falho sem conta
  "occurredAt": "2026-11-27T12:00:00Z",           // obrigatório, ISO-8601
  "operationType": "CREATE",          // obrigatório: CREATE, UPDATE, DEACTIVATE, APPROVE, REJECT, AUTHENTICATION
  "entityType": "Professor",          // obrigatório
  "entityId": "83c1…",                // quando houver
  "oldValues": { "email": "ana@ucsal.br" },
  "newValues": { "email": "ana.nova@ucsal.br" }
}
```

São os campos do `AuditEvent` do monólito, mais o `eventId` (que vira o id do log) e o `source`. Valores com
chave sensível (`password`, `passwd`, `secret`, `hash`, `token`, sem diferenciar maiúsculas) são descartados
antes de gravar, como no `AuditLogRecorder` do monólito. O log nunca é alterado nem apagado (D08).

## Rodar

Requer Java 21 e Docker. O [discovery](https://github.com/p1lloww/TEDUND2BESMATT1GR2_DISCOVERY) e o RabbitMQ do
compose do [ORCHESTRATOR](https://github.com/p1lloww/TEDUND2BESMATT1GR2_ORCHESTRATOR) precisam estar no ar.

```bash
cp .env.example .env      # uma vez; SCEA_JWT_SECRET igual ao dos outros serviços
./mvnw spring-boot:run
```

O Spring Boot sobe o `compose.yaml` sozinho (PostgreSQL na porta 5437), aplica as migrations e registra o
serviço no Eureka. Ao parar a aplicação, o container do banco para junto; os dados ficam no volume `audit-db`.

| Endereço | O quê |
|---|---|
| http://localhost:8085/actuator/health | saúde (aberto, sem token) |
| http://localhost:8085/swagger-ui.html | Swagger (só em desenvolvimento) |
| `localhost:5437`, banco `scea_audit` | PostgreSQL do serviço (`DB_USER` / `DB_PASSWORD` do `.env`) |

Todas as outras rotas exigem o token do login (cabeçalho `Authorization: Bearer ...`), emitido pelo
identity-service.

## Como está montado

| Parte | Onde | De onde veio |
|---|---|---|
| Banco | `compose.yaml`, `src/main/resources/db/migration` | migrations da pasta `audit/` do monólito, com o log imutável |
| Código comum | `br.edu.ucsal.as.scea.shared` | cópia do `shared/` do monólito, sem `mail` (D50) |
| Segurança | `shared/security/SecurityConfig`, `JwtConfig` | resource server: confere assinatura, expiração e emissor do JWT HS256 (D49) |
| Módulo | `br.edu.ucsal.as.scea.audit` | consumidor do RabbitMQ (`messaging`, AUD-02) e a consulta do log (`GET /audit-logs`, `GET /audit-logs/entity-types`, só ADMIN, AUD-03) |

Sem CORS aqui: só o gateway conversa com o navegador.

## Testes

```bash
./mvnw test
```

Usam um PostgreSQL descartável (Testcontainers), por isso precisam do Docker. Conferem a tabela criada
pelo Flyway, o log imutável (INSERT aceito; UPDATE, DELETE e TRUNCATE recusados), o health e o resource server (sem token, token de outro segredo e token expirado recebem 401;
token válido passa), além dos testes do `shared/` herdados do monólito.

## Versões

Spring Boot 4.1.3, Spring Cloud 2025.1.5, Java 21, PostgreSQL 17.
