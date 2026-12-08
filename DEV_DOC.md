# RotaCerta Integração — Guia do Desenvolvedor

Este documento explica como configurar, rodar, testar e manter o projeto RotaCerta Integração em ambiente de desenvolvimento e producao.

---

## 1. Visao Geral da Arquitetura

O projeto e um backend Spring Boot (Java 21) que:

- Se autentica no portal RotaCerta via API (`POST /api/_/auth/sessao`)
- Busca entregas paginadas (`GET /api/_/v2/entregas`)
- Persiste entregas e ocorrencias em PostgreSQL local
- Exibe os dados via interface web Thymeleaf
- Executa sincronizacao automatica agendada
- Expõe endpoints manuais de sincronizacao

### Componentes principais

| Componente | Responsabilidade |
|------------|-----------------|
| `RotacertaApplication` | Classe principal, @EnableScheduling |
| `PortalAuthService` | Login, renovacao de token, gerencia access token em memoria |
| `PortalClient` | Cliente HTTP com retry/backoff+jitter, respeito a 429 e 401 |
| `EntregaService` | Carga inicial, sincronizacao incremental, upsert por codigo_rastreio |
| `EntregaController` | Interface web: listagem, detalhes, sincronizacao |
| `SyncController` | Endpoints manuais: `POST /api/sync/forcar`, `GET /api/sync/status` |
| `JacksonConfig` | ObjectMapper SNAKE_CASE, fuso horario Brasília |
| `PortalConfig` | Propriedades mapeadas do application.yml/.env |
| `DemoDataLoader` | Dados de exemplo quando banco vazio e sem credenciais do portal |

---

## 2. Estrutura de Diretorios

```
rotacerta-integracao-aprimorado/
├── docker-compose.yml      # PostgreSQL 15 + app (5432, 8080)
├── Dockerfile              # Copia JAR pré-compilado e roda a app
├── pom.xml                 # Maven (Spring Boot 3.2.5, Java 21)
├── mvnw                    # Maven Wrapper
├── .env.example            # Modelo de variaveis de ambiente
├── .gitignore              # Ignora .env, target/, IDEs, db_data/
├── README.md               # Documentacao para usuario final
├── DEV_DOC.md              # Este arquivo (documentacao para desenvolvedores)
├── src/
│   ├── main/java/com/rotacerta/
│   │   ├── RotacertaApplication.java
│   │   ├── collector/
│   │   │   ├── EntregaService.java      # Carga inicial, sync agendada
│   │   │   ├── PortalAuthService.java   # Login, token, renovacao
│   │   │   ├── PortalClient.java        # REST client com retry/backoff
│   │   │   └── dto/                     # EntregaDto, EntregasPageDto, LoginResponse
│   │   ├── config/
│   │   │   ├── PortalConfig.java        # Props do portal (base-url, endpoints)
│   │   │   ├── JacksonConfig.java       # ObjectMapper, fuso horario Brasilia
│   │   │   └── DemoDataLoader.java      # Seed de dados quando banco vazio
│   │   ├── persistence/
│   │   │   ├── entity/
│   │   │   │   ├── Entrega.java         # Entidade entregas (+ metodos *Brasilia)
│   │   │   │   └── Ocorrencia.java      # Entidade ocorrencias (+ getOcorridoEmBrasilia)
│   │   │   └── repository/
│   │   │       ├── EntregaRepository.java
│   │   │       └── OcorrenciaRepository.java (dedup via SQL)
│   │   └── web/
│   │       ├── EntregaController.java   # /entregas, /entregas/{id}, /sincronizacao
│   │       └── SyncController.java      # /api/sync/forcar, /api/sync/status
│   ├── main/resources/
│   │   ├── application.yml              # Configuracao completa
│   │   ├── db/migration/
│   │   │   └── V1__initial_schema.sql   # Schema Flyway
│   │   └── templates/
│   │       ├── listagem.html            # Listagem com datas em Brasilia
│   │       ├── detalhes.html            # Detalhes com datas em Brasilia
│   │       ├── sincronizacao.html       # Pagina de sincronizacao
│   │       └── erro.html                # Pagina de erro
│   └── test/java/com/rotacerta/
│       ├── collector/
│       │   ├── EntregaServiceTest.java  # Mapeamento DTO→entidade
│       │   ├── DedupEFusoHorarioTest.java # Fuso horario Brasília
│       │   └── ValidacaoEntradaTest.java # Validacao de DTOs
│       └── security/
│           └── SecurityTest.java         # Nao vazar credenciais em logs/erros
```

---

## 3. Configuracao do Ambiente

### 3.1 Criar o arquivo .env

```bash
cp .env.example .env
```

Edite o `.env` e preencha:

```env
# Banco de dados
DB_NAME=rotacerta
DB_USER=rotacerta
DB_PASSWORD=rotacerta123

# Portal RotaCerta (OBRIGATORIO para sincronizacao)
PORTAL_LOGIN=seu_login_aqui
PORTAL_SENHA=sua_senha_aqui

# Cliente do portal
X_RC_CLIENT=portal-web/3.4.1
PORTAL_BASE_URL=https://rotacerta.solucoesterceirizadas.com.br
```

> **SEGURANCA:** O `.env` esta no `.gitignore`. Nunca commite credenciais reais.

### 3.2 Variaveis de ambiente disponiveis

| Variavel | Descricao | Default |
|----------|-----------|---------|
| `DB_NAME` | Nome do banco PostgreSQL | `rotacerta` |
| `DB_USER` | Usuario do banco | `rotacerta` |
| `DB_PASSWORD` | Senha do banco | `rotacerta123` |
| `PORTAL_LOGIN` | Login do portal RotaCerta | (vazio) |
| `PORTAL_SENHA` | Senha do portal RotaCerta | (vazio) |
| `PORTAL_BASE_URL` | URL base da API do portal | `https://rotacerta.solucoesterceirizadas.com.br` |
| `X_RC_CLIENT` | Header de identificacao do cliente | `portal-web/3.4.1` |

---

## 4. Como Rodar com Docker (Recomendado)

```bash
# 1. Configurar ambiente
cp .env.example .env
# editar .env com PORTAL_LOGIN e PORTAL_SENHA

# 2. Subir containers (o Docker compila e roda tudo)
docker compose up --build -d

# 3. Acessar a interface
http://localhost:8080/entregas

# 4. Forcar sincronizacao manual (opcional)
curl -X POST http://localhost:8080/api/sync/forcar

# 5. Verificar status da sincronizacao
curl http://localhost:8080/api/sync/status

# 6. Parar containers
docker compose down
```

### Logs em tempo real

```bash
docker compose logs -f app
docker compose logs -f db
```

---

## 5. Como Rodar Localmente (Sem Docker)

### Requisitos

- Java 21 (OpenJDK 21)
- Maven 3.9+
- PostgreSQL 15 rodando na porta 5432 com banco `rotacerta`

### Passos

```bash
# 1. Criar banco PostgreSQL
createdb -U postgres rotacerta

# 2. Configurar .env
cp .env.example .env
# editar .env com credenciais

# 3. Compilar
./mvnw clean package -DskipTests

# 4. Rodar
./mvnw spring-boot:run
# ou
java -jar target/rotacerta-integracao-1.0.0.jar
```

A aplicacao fica disponível em `http://localhost:8080/entregas`.

---

## 6. Endpoints da Aplicacao

### Interface Web

| Endpoint | Metodo | Descricao |
|----------|--------|-----------|
| `/` | GET | Redireciona para `/entregas` |
| `/entregas` | GET | Listagem paginada com filtro por status e busca |
| `/entregas/{codigoRastreio}` | GET | Detalhes de uma entrega com historico de ocorrencias |
| `/entregas/sincronizacao` | GET | Status da ultima sincronizacao |

### API de Sincronizacao

| Endpoint | Metodo | Descricao |
|----------|--------|-----------|
| `/api/sync/forcar` | POST | Forca sincronizacao completa (carga inicial ou incremental) |
| `/api/sync/status` | GET | Retorna total de entregas e ultima sincronizacao |

Exemplo de resposta do `/api/sync/status`:
```json
{
  "totalEntregas": 440,
  "ultimaSincronizacao": "07/12/2026 16:58:46"
}
```

---

## 7. Configuracao de Sincronizacao

No `application.yml`:

```yaml
collector:
  inicial-delay-ms: 5000           # Delay inicial apos iniciar (ms)
  sincronizacao-intervalo-ms: 300000  # Intervalo entre sincronizacoes (5 min)
  pagina-tamanho: 20               # Registros por pagina
  max-retries: 15                  # Tentativas de retry por requisicao
  backoff-initial-ms: 2000         # Backoff inicial (ms)
  backoff-max-ms: 60000            # Backoff maximo (ms)
  conexao-timeout-ms: 15000        # Timeout de conexao (ms)
  leitura-timeout-ms: 45000        # Timeout de leitura (ms)
```

**Cuidado:** Reduzir `sincronizacao-intervalo-ms` pode causar rate limit (429) no portal RotaCerta. O valor atual (5 min) e conservador para evitar bloqueios.

---

## 8. Executando os Testes

O projeto contem 12 testes JUnit 5 + Mockito:

```bash
# Rodar todos os testes
./mvnw test

# Rodar apenas testes de seguranca
./mvnw test -Dtest=SecurityTest

# Rodar apenas testes de validacao
./mvnw test -Dtest=ValidacaoEntradaTest

# Rodar apenas testes de fuso horario e dedup
./mvnw test -Dtest=DedupEFusoHorarioTest

# Rodar apenas testes de servico
./mvnw test -Dtest=EntregaServiceTest
```

### Cobertura dos testes

| Classe de teste | O que cobre |
|-----------------|-------------|
| `EntregaServiceTest` | Mapeamento DTO→entidade, campos nulos (destinatario/origem) |
| `ValidacaoEntradaTest` | Validacao `@NotBlank`, `@NotNull`, `@PositiveOrZero` |
| `DedupEFusoHorarioTest` | Conversao de fuso horario Brasilia, dados nulos |
| `SecurityTest` | Nao vazar credenciais/tokens em mensagens de erro |

---

## 9. Guia de Seguranca

### O que NAO fazer

- **Nunca** commite o arquivo `.env` (contem `PORTAL_LOGIN` e `PORTAL_SENHA`)
- **Nunca** logue tokens de acesso ou senhas
- **Nunca** exponha o endpoint `/api/sync/forcar` sem autenticacao em producao
- **Nunca** reduza `sincronizacao-intervalo-ms` abaixo de 5 minutos sem consultar o suporte do portal

### O que o codigo ja faz para proteger

- Login serializado com Jackson (`ObjectMapper`) — sem concatenação manual de JSON
- Token de acesso mantido apenas em memoria (não gravado em arquivo)
- Mensagens de erro de autenticacao nao vazam corpo da resposta HTTP (evita expor senhas/tokens)
- `log.debug` que imprimia corpo bruto da resposta da API foi removido
- Variaveis de ambiente sensiveis mapeadas via `${VAR:}` com default vazio

---

## 10. Rate Limit do Portal RotaCerta

O portal pode retornar HTTP 429 (Too Many Requests) se houver muitas requisicoes em sequencia curta.

### Sinais de rate limit

- Logs da app mostram: `Rate limit (429) na página X - tentativa N/15`
- Interface web fica vazia (nenhum pedido carregado)
- Mensagem no site do portal: "Muitas consultas em sequência. Aguarde alguns segundos e tente novamente."

### O que a aplicacao faz automaticamente

- Aguarda o `Retry-After` informado pelo portal (se houver)
- Usa backoff exponencial com jitter (até 60s entre tentativas)
- Faz até 15 tentativas por requisicao antes de desistir
- Pausa de 1 segundo entre paginas durante a carga inicial

### O que voce deve fazer se houver bloqueio

1. **Pare o container:** `docker compose stop app`
2. **Aguarde 15–30 minutos** para o rate limit esfriar
3. **Entre em contato com o suporte do RotaCerta:**
   - Pergunte qual e o limite de requisicoes por minuto/hora
   - Pergunte se suas credenciais foram bloqueadas
   - Pergunte se existe uma API dedicada para integracao (webhook, endpoint incremental)
4. **Reinicie:** `docker compose start app`
5. **Ou force sincronizacao:** `curl -X POST http://localhost:8080/api/sync/forcar`

---

## 11. Banco de Dados

### Tabelas criadas pelo Flyway

| Tabela | Descricao |
|--------|-----------|
| `entregas` | Entregas do portal (chave: `codigo_rastreio`) |
| `ocorrencias` | Historico de ocorrencias (append-only, dedup por chave composta) |

### Indices

- `idx_entregas_status` — consultas por status
- `idx_entregas_atualizado_em` — ordenacao por ultima atualizacao
- `idx_entregas_destinatario_nome` — busca por destinatario
- `idx_entregas_nota_fiscal` — busca por nota fiscal
- `idx_entregas_pedido_cliente` — busca por pedido do cliente
- `idx_ocorrencias_entrega` — ocorrencias por entrega
- `idx_ocorrencias_ocorrido_em` — ocorrencias por data

### Reset do banco (apenas desenvolvimento)

```bash
docker compose down -v
docker compose up --build -d
```

> **ATENCAO:** `down -v` apaga todos os dados do banco.

---

## 12. Troubleshooting

| Problema | Causa provavel | Solucao |
|----------|---------------|---------|
| Tela vazia, nenhum pedido | Banco vazio, credenciais nao configuradas ou rate limit | Configurar `.env`, aguardar rate limit, reiniciar |
| Erro 429 nos logs | Muitas requisicoes ao portal | Parar container, aguardar 15-30 min, contatar suporte |
| Erro 401 nos logs | Credenciais invalidas ou expiradas | Verificar `PORTAL_LOGIN`/`PORTAL_SENHA` no `.env` |
| Aplicacao nao inicia | Banco PostgreSQL nao esta rodando | Iniciar `docker compose up db` ou PostgreSQL local |
| Tabelas nao existem | Flyway nao executou | Verificar logs, executar `docker compose down -v` e subir novamente |
| Datas em UTC no navegador | Fuso horario nao aplicado | Verificar se `TZ: America/Sao_Paulo` esta no docker-compose e se os metodos `*Brasilia` estao nos templates |

---

## 12. Como Contribuir

1. Crie um branch: `git checkout -b feature/minha-melhoria`
2. Faça suas alteracoes
3. Adicione ou atualize testes se necessário
4. Rode os testes: `./mvnw test`
5. Verifique que nao ha vazamento de credenciais em logs
6. Commit e abra um Pull Request

---

## 13. Licenca

Projeto interno de integracao com o portal RotaCerta Logistica.
