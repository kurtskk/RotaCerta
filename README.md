# RotaCerta Integração — README Técnico

Backend Spring Boot (Java 21) que sincroniza entregas do portal logístico RotaCerta com um banco PostgreSQL local e exibe os dados via interface web Thymeleaf.

---

## O que foi construído

Uma aplicação que:
1. **Se autentica no portal RotaCerta** (login via `POST /api/_/auth/sessao`, renovação de token em 401)
2. **Baixa todas as entregas** do portal paginadas (`GET /api/_/v2/entregas?pagina=&por_pagina=&ordenar=`)
3. **Persiste entregas e ocorrências** em PostgreSQL local (upsert por `codigo_rastreio`, ocorrências append-only)
4. **Exibe os dados** via interface web Thymeleaf (`/entregas`, `/entregas/{codigo}`, `/entregas/sincronizacao`)
5. **Mantém sincronização automática** a cada 5 minutos, com endpoint manual para forçar atualização (`POST /api/sync/forcar`)

---

## Problema inicial e correções aplicadas

### 1. Pedidos não apareciam (banco com 0 linhas)

**Causa:** O método `cargaInicial()` estava anotado com `@Transactional`. Isso colocava toda a carga inicial (centenas de páginas × 20 entregas) em uma única transação aberta. Nada era commitado no banco até o método terminar completamente — e como ele nunca concluía (centenas de páginas + rate limit do portal), nada jamais era persistido. Além disso, chamadas internas `this.processarEntregas()` dentro da mesma classe não passavam pelo proxy AOP do Spring, então o `@Transactional` de `processarEntregas()` era ignorado.

**Correção:**
- Removi o `@Transactional` de `cargaInicial()`. Agora cada página de 20 entregas é commitada individualmente via `processarEntregas()` (que mantém seu próprio `@Transactional`).
- Usei `ApplicationContext.getBean(EntregaService.class).processarEntregas()` para forçar a chamada via proxy Spring e ativar o `@Transactional` nas chamadas internas.

### 2. Horário em UTC em vez de Brasília

**Causa:** O container rodava com `TZ=Etc/UTC` e o `OffsetDateTime` preservava o offset UTC do banco. O Thymeleaf usava `#temporals.format()` que não converte fuso horário, exibindo 19:58 em vez de 16:58.

**Correção:**
- Adicionei `TZ: America/Sao_Paulo` no `docker-compose.yml` e corrigi o `ENTRYPOINT` do Dockerfile para expandir `$JAVA_OPTS` (que já tinha `-Duser.timezone=America/Sao_Paulo`).
- Adicionei métodos `getAtualizadoEmBrasilia()`, `getCriadoEmBrasilia()`, `getEntregueEmBrasilia()` na entidade `Entrega` e `getOcorridoEmBrasilia()` na entidade `Ocorrencia`.
- Ajustei os templates `listagem.html` e `detalhes.html` para usar esses métodos.

### 3. Banco vazio ao subir

**Causa:** `ddl-auto: validate` não cria tabelas, apenas valida. Se o banco estivesse vazio, a aplicação falhava.

**Correção:** Alterei para `ddl-auto: update` para que o Hibernate crie as tabelas automaticamente.

---

## Decisões técnicas e por que cada uma

| Decisão | Por que |
|---------|---------|
| **Upsert por `codigo_rastreio`** | É a chave única do portal. Garante que cada entrega apareça uma vez só, no estado mais recente. |
| **Ocorrências append-only com dedup por chave composta** | O histórico nunca é apagado. Dedup usa `(entrega, tipo, descricao, ocorrido_em)` via constraint única no banco e `EXISTS` em SQL, não trazendo todos os registros para o Java. |
| **Commit por página na carga inicial** | Evita transação gigante que bloqueia o banco ou perde tudo se falhar. Cada página de 20 entregas é persistida separadamente. |
| **Chamada via proxy Spring (`ApplicationContext.getBean`)** | Chamadas internas `this.metodo()` não ativam `@Transactional`. Forçar via proxy garante que cada commit funcione. |
| **Sincronização sem filtro de data no portal** | O portal não expõe filtro de data na listagem. Baixo todas as páginas e filtro localmente por `atualizado_em` após a última sincronização. |
| **15 tentativas de retry com backoff exponencial** | O portal retorna 429 frequentemente. Mais tentativas permitem completar a carga mesmo que demore mais tempo. |
| **Pausa de 1 segundo entre páginas** | Respeita o rate limit do portal (~40 req/janela) sem ser excessivamente lento. |
| **`ddl-auto: update`** | Cria tabelas automaticamente ao subir, evitando falha em banco vazio. |
| **Fuso horário de Brasília em todos os métodos de data** | O portal retorna UTC; a interface deve mostrar horário de Brasília para o usuário final. |
| **JSON seguro com Jackson no login** | Substituiu concatenação manual de string com `escapeJson`, removendo risco de escaping incompleto/injeção. |
| **Sem logs de corpo da resposta** | Removi `log.debug` que imprimia corpo bruto da API, evitando vazamento acidental de dados sensíveis. |
| **Validação de entrada nos DTOs** | `@NotBlank`, `@NotNull`, `@PositiveOrZero` nos campos críticos (`codigo_rastreio`, `status`, `peso_kg`, `volumes`). |

---

## Melhorias de segurança e padrão ouro

1. **JSON seguro:** Login serializado com `ObjectMapper` (Jackson) em vez de string concatenada manualmente.
2. **Dedup no banco:** `existsByEntregaCodigoRastreioAndTipoAndDescricaoAndOcorridoEm` via SQL em vez de `stream().anyMatch()` no Java.
3. **Sem vazamento em logs:** Removido `log.debug` que imprimia corpo bruto da resposta da API.
4. **Validação de entrada:** `EntregaDto` com constraints do Jakarta Validation.
5. **Testes unitários:** 12 testes JUnit 5 + Mockito cobrindo mapeamento DTO→entidade, validação de entrada, fuso horário de Brasília e segurança (não vazar credenciais em mensagens de erro).

---

## Testes implementados

| Classe de teste | O que cobre |
|-----------------|-------------|
| `EntregaServiceTest` | Mapeamento DTO→entidade, campos nulos (destinatário/origem ausentes) |
| `ValidacaoEntradaTest` | `@NotBlank` (código rastreio, status), `@NotNull` e `@PositiveOrZero` (peso, volumes) |
| `DedupEFusoHorarioTest` | Conversão de fuso horário Brasília, dados nulos, fuso `America/Sao_Paulo` |
| `SecurityTest` | Mensagens de erro não vazam senha/token/authorization/nomes de variáveis de ambiente |

**Total: 12 testes, todos passando.**

---

## Como executar do zero

### Com Docker Compose (recomendado)

```bash
cd /home/kurtskk/rotacerta-integracao-aprimorado

# 1. Copiar o arquivo de exemplo de ambiente
cp .env.example .env

# 2. Editar o .env e preencher PORTAL_LOGIN e PORTAL_SENHA
# (use suas credenciais reais do portal RotaCerta)

# 3. Subir os containers (o Docker compila e roda tudo)
docker compose up --build -d

# 4. Acessar a interface
http://localhost:8080/entregas

# 5. Forçar sincronização manual (opcional)
curl -X POST http://localhost:8080/api/sync/forcar

# 6. Verificar status da sincronização
curl http://localhost:8080/api/sync/status

# 7. Parar os containers
docker compose down
```

### Sem Docker

```bash
# 1. Ter PostgreSQL rodando na porta 5432 com banco 'rotacerta'
# 2. Copiar e configurar o .env
cp .env.example .env

# 3. Compilar
./mvnw clean package -DskipTests

# 4. Rodar
./mvnw spring-boot:run
# ou
java -jar target/rotacerta-integracao-1.0.0.jar

# 5. Acessar
http://localhost:8080/entregas
```

### Logs em tempo real

```bash
docker compose logs -f app
docker compose logs -f db
```

---

## O que ficou de fora e o que faria com mais tempo

### Ficou de fora

- **Testes de integração com o portal real:** não foi possível testar com credenciais reais do portal durante o desenvolvimento.
- **Cache de respostas do portal:** poderia reduzir o número de requisições em sincronizações frequentes.
- **Webhook ou notificação push:** a aplicação ainda faz polling (solicitação periódica) em vez de ser notificada pelo portal.
- **Autenticação na interface web:** atualmente qualquer pessoa que acesse a URL pode ver as entregas.
- **Métricas e alertas:** não há monitoramento do tempo de resposta do portal ou taxa de erro.
- **Paginação otimizada na sincronização incremental:** atualmente baixa todas as páginas e filtra localmente.

### O que faria com mais tempo

- Implementar cache local de respostas do portal para evitar requisições desnecessárias.
- Adicionar autenticação na interface web (login local).
- Implementar métricas Prometheus/Grafana para observar o comportamento da integração.
- Adicionar testes de carga para validar o comportamento sob muitas requisições.
- Criar um mecanismo de webhook se o portal suportar, eliminando a necessidade de polling.

---

## Segurança

- O arquivo `.env` contém credenciais sensíveis e está no `.gitignore` — **nunca commite**.
- Use `.env.example` como modelo para criar seu `.env` local.
- Nenhuma senha ou token é gravado em arquivo ou log.
- O token de acesso é mantido apenas em memória durante a execução da aplicação.
- Mensagens de erro de autenticação não vazam o corpo da resposta do portal.

---

## Aviso sobre Rate Limit do Portal RotaCerta

O portal RotaCerta pode bloquear requisições se houver muitas consultas em sequência curta. Se a interface ficar vazia após configurar o `.env`:

1. Aguarde 15–30 minutos para o rate limit do portal esfriar.
2. Reinicie a aplicação: `docker compose restart app`.
3. Ou force sincronização manual: `curl -X POST http://localhost:8080/api/sync/forcar`.

Se o problema persistir, entre em contato com o suporte do RotaCerta para solicitar aumento do limite de requisições da API.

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
