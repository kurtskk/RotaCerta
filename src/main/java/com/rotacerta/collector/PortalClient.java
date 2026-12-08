package com.rotacerta.collector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rotacerta.config.PortalConfig;
import com.rotacerta.collector.dto.EntregasPageDto;
import com.rotacerta.collector.dto.EntregaDto;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Cliente HTTP para a API do portal RotaCerta.
 *
 * Implementa:
 * - Timeout de conexão e leitura
 * - Retry com exponential backoff + jitter, com MUITAS tentativas para respeitar rate limit
 * - Respeito a HTTP 429 (rate limit) e Retry-After
 * - Detecção de 401 token_expirado com renovação automática
 * - Não loga tokens ou credenciais
 *
 * Configurado para ser resiliente ao rate limit do portal:
 * - Até 15 tentativas por requisição
 * - Backoff inicial de 2 segundos, máximo de 60 segundos
 * - Pausa de 1 segundo entre páginas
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

    public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
    public void setBackoffInitialMs(long backoffInitialMs) { this.backoffInitialMs = backoffInitialMs; }
    public void setBackoffMaxMs(long backoffMaxMs) { this.backoffMaxMs = backoffMaxMs; }

    /**
     * Busca uma página de entregas da listagem paginada.
     * Implementa retry com backoff exponencial e renovação de token em caso de 401.
     * Em caso de 429 (rate limit), aguarda o Retry-After ou backoff exponencial
     * e tenta novamente, permitindo completar a carga mesmo que demore mais tempo.
     */
    public EntregasPageDto buscarEntregasPagina(int pagina, int porPagina, String ordenar) {
        int tentativa = 0;
        long tempoEspera = backoffInitialMs;

        while (true) {
            tentativa++;
            try {
                UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(config.getFullEntregasUrl())
                        .queryParam("pagina", pagina)
                        .queryParam("por_pagina", porPagina)
                        .queryParam("ordenar", ordenar);

                HttpEntity<String> request = new HttpEntity<>(authService.headersAutenticados());

                ResponseEntity<String> response = restTemplate.exchange(
                        builder.toUriString(),
                        org.springframework.http.HttpMethod.GET,
                        request,
                        String.class);

                try {
                    return objectMapper.readValue(response.getBody(), EntregasPageDto.class);
                } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                    throw new RuntimeException("Erro ao fazer parse da resposta de entregas: " + e.getMessage(), e);
                }

            } catch (HttpClientErrorException.Unauthorized e) {
                // 401: tentar renovar token, se falhar fazer login completo
                if (tentativa <= maxRetries) {
                    if (authService.renovarToken()) {
                        continue;
                    }
                    // Renovação falhou, tentar login completo
                    authService.autenticar();
                    continue;
                }
                throw new RuntimeException("Falha de autenticação após renovação: " + e.getStatusCode(), e);

            } catch (HttpClientErrorException.TooManyRequests e) {
                // 429: respeitar Retry-After ou backoff exponencial
                // Mais tentativas permitem completar a carga mesmo com rate limit agressivo
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Rate limit excedido após " + maxRetries + " tentativas", e);
                }
                long retryAfter = extrairRetryAfter(e);
                aguardar(retryAfter > 0 ? retryAfter : tempoEspera);
                tempoEspera = Math.min(tempoEspera * 2 + jitter(), backoffMaxMs);
                log.warn("Rate limit (429) na página {} - tentativa {}/{}, aguardando {}ms",
                        pagina, tentativa, maxRetries, tempoEspera);
                continue;

            } catch (HttpClientErrorException | HttpServerErrorException e) {
                // Erros HTTP 4xx/5xx: retry com backoff
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Erro HTTP " + e.getStatusCode() + " após " + maxRetries + " tentativas", e);
                }
                aguardar(tempoEspera);
                tempoEspera = Math.min(tempoEspera * 2 + jitter(), backoffMaxMs);
                continue;

            } catch (RestClientException e) {
                // Indisponibilidade de rede: retry com backoff
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Portal indisponível após " + maxRetries + " tentativas", e);
                }
                aguardar(tempoEspera);
                tempoEspera = Math.min(tempoEspera * 2 + jitter(), backoffMaxMs);
                continue;
            }
        }
    }

    /**
     * Busca os detalhes de uma entrega pelo código de rastreio.
     * Retorna o DTO da entrega com ocorrências.
     */
    public EntregaDto buscarDetalheEntrega(String codigoRastreio) {
        int tentativa = 0;
        long tempoEspera = backoffInitialMs;

        while (true) {
            tentativa++;
            try {
                String url = config.getFullEntregaDetalheUrl(codigoRastreio);
                HttpEntity<String> request = new HttpEntity<>(authService.headersAutenticados());

                ResponseEntity<String> response = restTemplate.exchange(
                        url,
                        org.springframework.http.HttpMethod.GET,
                        request,
                        String.class);

                try {
                    return objectMapper.readValue(response.getBody(), EntregaDto.class);
                } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                    throw new RuntimeException("Erro ao fazer parse da resposta de detalhes da entrega", e);
                }

            } catch (HttpClientErrorException.Unauthorized e) {
                // 401: tentar renovar token, se falhar fazer login completo
                if (tentativa <= maxRetries) {
                    if (authService.renovarToken()) {
                        continue;
                    }
                    // Renovação falhou, tentar login completo
                    authService.autenticar();
                    continue;
                }
                throw new RuntimeException("Falha de autenticação ao buscar detalhes: " + e.getStatusCode(), e);

            } catch (HttpClientErrorException.TooManyRequests e) {
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Rate limit excedido ao buscar detalhes", e);
                }
                long retryAfter = extrairRetryAfter(e);
                aguardar(retryAfter > 0 ? retryAfter : tempoEspera);
                tempoEspera = Math.min(tempoEspera * 2 + jitter(), backoffMaxMs);
                continue;

            } catch (HttpClientErrorException | HttpServerErrorException e) {
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Erro HTTP " + e.getStatusCode() + " ao buscar detalhes", e);
                }
                aguardar(tempoEspera);
                tempoEspera = Math.min(tempoEspera * 2 + jitter(), backoffMaxMs);
                continue;

            } catch (RestClientException e) {
                if (tentativa > maxRetries) {
                    throw new RuntimeException("Portal indisponível ao buscar detalhes", e);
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
     */
    public List<EntregaDto> buscarTodasEntregas() {
        List<EntregaDto> todas = new ArrayList<>();
        int pagina = 1;
        int porPagina = 20;
        String ordenar = "-criado_em";

        EntregasPageDto primeira = buscarEntregasPagina(pagina, porPagina, ordenar);
        if (primeira == null || primeira.getItens() == null) {
            return todas;
        }

        todas.addAll(primeira.getItens());
        Integer totalPaginas = primeira.getTotal_paginas();

        if (totalPaginas == null || totalPaginas <= 1) {
            return todas;
        }

        for (int p = 2; p <= totalPaginas; p++) {
            EntregasPageDto paginaResult = buscarEntregasPagina(p, porPagina, ordenar);
            if (paginaResult != null && paginaResult.getItens() != null) {
                todas.addAll(paginaResult.getItens());
            }
            // Pausa de 1 segundo entre páginas para respeitar rate limit
            aguardar(1000);
        }

        return todas;
    }
}
