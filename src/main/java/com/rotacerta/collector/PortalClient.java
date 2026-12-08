package com.rotacerta.collector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rotacerta.config.PortalConfig;
import com.rotacerta.collector.dto.EntregasPageDto;
import com.rotacerta.collector.dto.EntregaDto;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.util.UriComponentsBuilder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Collections;
import java.util.function.Supplier;

/**
 * Cliente HTTP para a API do portal RotaCerta.
 *
 * Implementa:
 * - Timeout de conexão e leitura
 * - Retry com exponential backoff + jitter, apenas para erros que podem se resolver
 *   (429, 5xx, falha de rede). Erros 400/403/404 NÃO são repetidos.
 * - Respeito a HTTP 429 (rate limit) e Retry-After
 * - Detecção de 401 token_expirado com renovação automática
 * - Não loga tokens ou credenciais
 */
@Service
public class PortalClient {

    private final PortalConfig config;
    private final PortalAuthService authService;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    private int maxRetries = 15;
    private long backoffInitialMs = 2000;
    private long backoffMaxMs = 60000;

    private static final Logger log = LoggerFactory.getLogger(PortalClient.class);

    public PortalClient(PortalConfig config, PortalAuthService authService,
                        RestTemplateBuilder restTemplateBuilder, ObjectMapper objectMapper) {
        this.config = config;
        this.authService = authService;
        this.objectMapper = objectMapper;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofMillis(15000))
                .setReadTimeout(Duration.ofMillis(45000))
                .build();
    }

    /**
     * Busca uma página de entregas da listagem paginada.
     */
    public EntregasPageDto buscarEntregasPagina(int pagina, int porPagina, String ordenar) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(config.getFullEntregasUrl())
                .queryParam("pagina", pagina)
                .queryParam("por_pagina", porPagina)
                .queryParam("ordenar", ordenar);

        HttpEntity<String> request = new HttpEntity<>(authService.headersAutenticados());

        return executarComRetry(() -> {
            ResponseEntity<String> response = restTemplate.exchange(
                    builder.toUriString(), HttpMethod.GET, request, String.class);
            try {
                return objectMapper.readValue(response.getBody(), EntregasPageDto.class);
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new RuntimeException("Erro ao fazer parse da resposta de entregas: " + e.getMessage(), e);
            }
        }, "buscarEntregasPagina(pagina=" + pagina + ")");
    }

    /**
     * Busca os detalhes de uma entrega pelo código de rastreio.
     * Retorna o DTO da entrega com ocorrências.
     */
    public EntregaDto buscarDetalheEntrega(String codigoRastreio) {
        String url = config.getFullEntregaDetalheUrl(codigoRastreio);
        HttpEntity<String> request = new HttpEntity<>(authService.headersAutenticados());

        return executarComRetry(() -> {
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.GET, request, String.class);
            try {
                return objectMapper.readValue(response.getBody(), EntregaDto.class);
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new RuntimeException("Erro ao fazer parse da resposta de detalhes da entrega", e);
            }
        }, "buscarDetalheEntrega(codigo=" + codigoRastreio + ")");
    }

    /**
     * Executa uma ação HTTP com retry.
     *
     * Repete apenas erros que podem se resolver com o tempo:
     * - 429 (rate limit): respeita Retry-After ou backoff exponencial
     * - 5xx (erro do servidor): backoff exponencial
     * - 401 (token expirado): renova o token e repete
     * - falha de rede: backoff exponencial
     *
     * Erros 400, 403, 404 NÃO são repetidos — não se resolvem sozinhos.
     */
    private <T> T executarComRetry(Supplier<T> acao, String contexto) {
        int tentativa = 0;
        long tempoEspera = backoffInitialMs;

        while (true) {
            tentativa++;
            try {
                return acao.get();

            } catch (HttpClientErrorException.Unauthorized e) {
                // 401: tentar renovar token, se falhar fazer login completo
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Falha de autenticação após renovação (" + contexto + "): "
                            + e.getStatusCode(), e);
                }
                if (authService.renovarToken()) {
                    continue;
                }
                authService.autenticar();
                continue;

            } catch (HttpClientErrorException.TooManyRequests e) {
                // 429: respeitar Retry-After ou backoff exponencial
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Rate limit excedido após " + maxRetries + " tentativas (" + contexto + ")", e);
                }
                long retryAfter = extrairRetryAfter(e);
                aguardar(retryAfter > 0 ? retryAfter : tempoEspera);
                tempoEspera = Math.min(tempoEspera * 2 + jitter(), backoffMaxMs);
                log.warn("Rate limit (429) {} - tentativa {}/{}, aguardando {}ms",
                        contexto, tentativa, maxRetries, tempoEspera);
                continue;

            } catch (HttpClientErrorException e) {
                // 400, 403, 404 etc.: não repetir — não se resolvem sozinhos
                throw new RuntimeException("Erro HTTP " + e.getStatusCode() + " (" + contexto + ")", e);

            } catch (HttpServerErrorException e) {
                // 5xx: repetir com backoff
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Erro HTTP " + e.getStatusCode() + " após " + maxRetries
                            + " tentativas (" + contexto + ")", e);
                }
                aguardar(tempoEspera);
                tempoEspera = Math.min(tempoEspera * 2 + jitter(), backoffMaxMs);
                continue;

            } catch (RestClientException e) {
                // Indisponibilidade de rede: repetir com backoff
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Portal indisponível após " + maxRetries + " tentativas (" + contexto + ")", e);
                }
                aguardar(tempoEspera);
                tempoEspera = Math.min(tempoEspera * 2 + jitter(), backoffMaxMs);
                continue;
            }
        }
    }

    private long extrairRetryAfter(HttpClientErrorException.TooManyRequests e) {
        try {
            String retryAfter = e.getResponseHeaders().getFirst("Retry-After");
            if (retryAfter != null) {
                return Long.parseLong(retryAfter.trim()) * 1000;
            }
        } catch (NumberFormatException ignored) {
        }
        return -1;
    }

    private void aguardar(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Thread interrompida durante espera", e);
        }
    }

    /**
     * Pausa entre páginas para respeitar o rate limit do portal.
     * Pausa de 1 segundo para ser conservador e evitar 429.
     */
    public void aguardarEntrePaginas() {
        aguardar(1000);
    }

    private long jitter() {
        // Adiciona até 800ms de jitter para evitar thundering herd
        return (long) (Math.random() * 800);
    }

    /**
     * Percorre todas as páginas de entregas e retorna a lista completa.
     * Usado na sincronização incremental.
     * Cada página aguarda 1 segundo para respeitar o rate limit do portal.
     *
     * @param ordenar critério de ordenação enviado ao portal (ex: "-criado_em" ou "-atualizado_em")
     * @param pararAntesDe data de corte: para de buscar páginas ao encontrar o primeiro
     *                     item com atualizado_em <= pararAntesDe (null = não para antecipadamente)
     */
    public java.util.List<EntregaDto> buscarTodasEntregas(String ordenar, java.time.OffsetDateTime pararAntesDe) {
        java.util.List<EntregaDto> todas = new java.util.ArrayList<>();
        int pagina = 1;
        int porPagina = 20;
        boolean encontrouAntigo = false;

        EntregasPageDto primeira = buscarEntregasPagina(pagina, porPagina, ordenar);
        if (primeira == null || primeira.getItens() == null) {
            return todas;
        }

        for (EntregaDto dto : primeira.getItens()) {
            if (pararAntesDe != null && dto.getAtualizado_em() != null
                    && !dto.getAtualizado_em().isAfter(pararAntesDe)) {
                encontrouAntigo = true;
                break;
            }
            todas.add(dto);
        }
        if (encontrouAntigo) {
            return todas;
        }

        Integer totalPaginas = primeira.getTotal_paginas();
        if (totalPaginas == null || totalPaginas <= 1) {
            return todas;
        }

        for (int p = 2; p <= totalPaginas; p++) {
            EntregasPageDto paginaResult = buscarEntregasPagina(p, porPagina, ordenar);
            if (paginaResult != null && paginaResult.getItens() != null) {
                for (EntregaDto dto : paginaResult.getItens()) {
                    if (pararAntesDe != null && dto.getAtualizado_em() != null
                            && !dto.getAtualizado_em().isAfter(pararAntesDe)) {
                        encontrouAntigo = true;
                        break;
                    }
                    todas.add(dto);
                }
                if (encontrouAntigo) {
                    break;
                }
            }
            // Pausa de 1 segundo entre páginas para respeitar rate limit
            aguardar(1000);
        }

        return todas;
    }

    /**
     * Percorre todas as páginas de entregas (ordenacao por -criado_em, sem parada antecipada).
     * Mantido para compatibilidade com a carga inicial.
     */
    public java.util.List<EntregaDto> buscarTodasEntregas() {
        return buscarTodasEntregas("-criado_em", null);
    }
}
