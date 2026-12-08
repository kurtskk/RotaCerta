package com.rotacerta.collector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rotacerta.config.PortalConfig;
import com.rotacerta.collector.dto.LoginResponse;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;

/**
 * Serviço de autenticação com o portal RotaCerta.
 *
 * Fluxo:
 * 1. Login: POST /api/_/auth/sessao com {"login","senha"} -> access_token
 * 2. Renovação: POST /api/_/auth/renovar quando token expira (401 token_expirado)
 * 3. O token é mantido em memória (não em log, não em arquivo)
 *
 * Nenhum token ou senha é registrado nos logs.
 */
@Service
public class PortalAuthService {

    private final PortalConfig config;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    private String accessToken;
    private boolean autenticado = false;

    public PortalAuthService(PortalConfig config, RestTemplateBuilder restTemplateBuilder,
                             ObjectMapper objectMapper) {
        this.config = config;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofMillis(10000))
                .setReadTimeout(Duration.ofMillis(30000))
                .build();
        this.objectMapper = objectMapper;
    }

    /**
     * Realiza o login no portal e armazena o access token.
     * Nunca loga o token nem a senha.
     */
    public void autenticar() {
        if (config.getLogin() == null || config.getLogin().isBlank()
                || config.getSenha() == null || config.getSenha().isBlank()) {
            throw new IllegalStateException("Credenciais do portal não configuradas. Defina PORTAL_LOGIN e PORTAL_SENHA.");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set("X-RC-Client", config.getXRcClient());

        // Serializa o corpo usando Jackson para evitar problemas de escaping manual
        Map<String, String> body = Map.of("login", config.getLogin(), "senha", config.getSenha());
        String jsonBody;
        try {
            jsonBody = objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new RuntimeException("Erro ao serializar credenciais de login", e);
        }

        HttpEntity<String> request = new HttpEntity<>(jsonBody, headers);

        try {
            ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                    config.getFullLoginUrl(), request, LoginResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                this.accessToken = response.getBody().getAccess_token();
                this.autenticado = true;
            } else {
                throw new RuntimeException("Login falhou sem retornar access_token. Status: " + response.getStatusCode());
            }
        } catch (HttpClientErrorException e) {
            // Não loga o corpo da resposta para evitar vazar credenciais
            throw new RuntimeException("Falha na autenticação: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            throw new RuntimeException("Erro de comunicação ao fazer login no portal", e);
        }
    }

    /**
     * Renova o access token quando expira.
     * Retorna true se a renovação teve sucesso.
     */
    public boolean renovarToken() {
        if (!autenticado) {
            return false;
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set("X-RC-Client", config.getXRcClient());

        HttpEntity<String> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                    config.getFullRenewUrl(), request, LoginResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                this.accessToken = response.getBody().getAccess_token();
                return true;
            }
            return false;
        } catch (HttpClientErrorException e) {
            this.autenticado = false;
            return false;
        } catch (RestClientException e) {
            return false;
        }
    }

    /**
     * Retorna o access token atual, autenticando se necessário.
     */
    public String getToken() {
        if (!autenticado || accessToken == null) {
            autenticar();
        }
        return accessToken;
    }

    /**
     * Headers padrão para requisições autenticadas.
     * O token é incluído mas NUNCA logado.
     */
    public HttpHeaders headersAutenticados() {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set("Authorization", "Bearer " + getToken());
        headers.set("X-RC-Client", config.getXRcClient());
        return headers;
    }

    public boolean isAutenticado() {
        return autenticado;
    }
}
