# RotaCerta Integração — README

Backend Spring Boot (Java 21) que sincroniza entregas do portal logístico RotaCerta com um banco PostgreSQL local e exibe os dados via interface web Thymeleaf.

**Rodar apenas com Docker Compose.** Não há suporte para execução sem Docker neste repositório (o `mvnw` não inclui a pasta `.mvn/wrapper` e o Maven não é pré-requisito).

---

## O que a aplicação faz

1. **Se autentica no portal RotaCerta** (login via `POST /api/_/auth/sessao`, renovação de token em 401)
2. **Baixa todas as entregas** do portal paginadas (`GET /api/_/v2/entregas?pagina=&por_pagina=&ordenar=`)
3. **Persiste entregas e ocorrências** em PostgreSQL local (upsert por `codigo_rastreio`, ocorrências append-only)
4. **Exibe os dados** via interface web Thymeleaf (`/entregas`, `/entregas/{codigo}`, `/entregas/sincronizacao`)
5. **Mantém sincronização automática** a cada 5 minutos, com endpoint manual para forçar atualização (`POST /api/sync/forcar`)

---

## Correções aplicadas (itens de correção de bugs)

| # | Problema | Correção |
|---|----------|----------|
| 1 | Flyway no pom mas desabilitado; `ddl-auto: create` cria tabelas automaticamente | `flyway-core` adicionado ao `pom.xml`, mas `flyway.enabled: false` no `application.yml` porque o Spring Boot 3.3.5 nao suporta PostgreSQL 15.20. `ddl-auto: create` cria as tabelas automaticamente na primeira subida — nao e necessario criar manualmente. |
| 2 | `@Transactional` gigante segurando conexão do banco por minutos durante chamadas HTTP | Removido de `sincronizarAgendado`, `sincronizarIncremental` e `forcarSincronizacaoCompleta`. Mantido apenas em `processarEntregas` / `processarUmaEntrega` (transações curtas de persistência). |
| 3 | `DemoDataLoader` gravando 3 entregas falsas no banco real | `DemoDataLoader.java` removido. Apenas um `CommandLineRunner` (`RotacertaApplication.inicializacao`) com `try/catch` com log. |
| 4 | Histórico de ocorrências vazio (detalhe nunca buscado) | `buscarDetalheEntrega()` chamado em `processarUmaEntrega` quando a listagem não traz o campo `ocorrencias`. |
| 5 | Dedup de ocorrências quebrado (`descricao` nullable → NULL não colide no Postgres; race condition verifica-então-insere) | Constraint única mudou para `(entrega_codigo_rastreio, tipo, ocorrido_em)`. Novo `insertOcorrenciaSemDuplicar` com `INSERT … ON CONFLICT DO NOTHING` (atômico). |
| 6/7 | Endpoint `/api/sync/forcar` expõe `e.getMessage()` ao cliente; `tamanho` da listagem sem teto | Mensagem de erro genérica ("Verifique os logs da aplicação"); erro logado internamente. Teto de página via `${web.page-size-max}` (default 100). |
| 7 | Retry repete 400/403/404 15 vezes | Retry unificado em `executarComRetry`: não repete 400/403/404. Só 429, 5xx, 401 e falha de rede. |
| 9 | Sem `.dockerignore`; volume nomeado não usado; senha default hardcoded | `.dockerignore` criado. Volume nomeado `rotacerta_db_data` removido do `docker-compose.yml`. Senha default `${DB_PASSWORD:}` (vazio). |

---

## Como executar do zero (apenas Docker)

```bash
# 1. Entre no diretório do projeto
cd /caminho/para/rotacerta-integracao-github

# 2. Copie o arquivo de exemplo de ambiente
cp .env.example .env

# 3. Edite o .env e preencha PORTAL_LOGIN e PORTAL_SENHA
# (use suas credenciais reais do portal RotaCerta)

# 4. Suba os containers (o Docker compila e roda tudo)
docker compose up --build -d

# 5. Acesse a interface
http://localhost:8080/entregas

# 6. (Opcional) Forçar sincronização manual
curl -X POST http://localhost:8080/api/sync/forcar

# 7. (Opcional) Verificar status da sincronização
curl http://localhost:8080/api/sync/status

# 8. Parar os containers
docker compose down
```

### Primeira subida

As tabelas do banco são criadas automaticamente pelo Hibernate (`ddl-auto: create`) na primeira inicialização. Não é necessário executar scripts SQL manualmente.


### Logs em tempo real

```bash
docker compose logs -f app
docker compose logs -f db
```

---

## Endpoints da aplicação

### Interface Web

| Endpoint | Método | Descrição |
|----------|--------|-----------|
| `/` | GET | Redireciona para `/entregas` |
| `/entregas` | GET | Listagem paginada com filtro por status e busca |
| `/entregas/{codigoRastreio}` | GET | Detalhes de uma entrega com histórico de ocorrências |
| `/entregas/sincronizacao` | GET | Status da última sincronização |

### API de Sincronização

| Endpoint | Método | Descrição |
|----------|--------|-----------|
| `/api/sync/forcar` | POST | Força sincronização completa (carga inicial ou incremental) |
| `/api/sync/status` | GET | Retorna total de entregas e última sincronização |

---

## Segurança

- O arquivo `.env` contém credenciais sensíveis e está no `.gitignore` — **nunca commite**.
- Use `.env.example` como modelo para criar seu `.env` local.
- Nenhuma senha ou token é gravado em arquivo ou log.
- O token de acesso é mantido apenas em memória durante a execução da aplicação.
- Mensagens de erro de autenticação não vazam o corpo da resposta do portal.

---

## Aviso sobre Rate Limit do Portal RotaCerta

O portal RotaCerta pode bloquear requisições se houver muitas consultas em sequência curta (HTTP 429). Se a interface ficar vazia após configurar o `.env`:

1. Aguarde 15–30 minutos para o rate limit do portal esfriar.
2. Reinicie a aplicação: `docker compose restart app`.
3. Ou force sincronização manual: `curl -X POST http://localhost:8080/api/sync/forcar`.

Se o problema persistir, entre em contato com o suporte do RotaCerta para solicitar aumento do limite de requisições da API.

---

## O que ficou de fora (limpezas não feitas)

As seguintes sugestões de limpeza foram identificadas mas **não implementadas** para evitar regressões sem poder compilar/testar:

- Converter DTOs para `record` (cortaria ~600 linhas de getters/setters, mas requer revisão de todos os pontos de uso)
- Centralizar fuso horário em um único `Formatter`/`@JsonFormat` e remover métodos `*Brasilia` das entidades
- Remover configurações `collector.*` e `management.*` não usadas no `application.yml`
- Remover métodos não usados do repositório (`findByAtualizadoEmAfter`, `countByEntrega`, `countByStatus`) e setters não usados do `PortalClient`
- Fundir README e DEV_DOC (atualmente se repetem e citam caminhos absolutos)

---

## Testes

Os testes existentes (`EntregaServiceTest`, `ValidacaoEntradaTest`, `DedupEFusoHorarioTest`, `SecurityTest`) e o novo `EntregaServiceIntegracaoTest` nao foram executados neste ambiente por falta de Maven. Para rodar quando o Maven estiver disponível:

```bash
./mvnw test
```

ou via Docker (a imagem builder ja inclui Maven):

```bash
docker compose build --no-cache
```
