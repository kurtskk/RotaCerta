package com.rotacerta.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Propriedades de configuração do portal RotaCerta.
 * Todas as chaves são mapeadas do application.yml ou variáveis de ambiente.
 */
@Configuration
@ConfigurationProperties(prefix = "portal")
public class PortalConfig {

    private String baseUrl = "https://rotacerta.solucoesterceirizadas.com.br";
    private String apiPrefix = "/api/_/";
    private String loginEndpoint = "/auth/sessao";
    private String renewEndpoint = "/auth/renovar";
    private String entregasEndpoint = "/v2/entregas";
    private String entregaDetalheEndpoint = "/v2/entregas/{codigo_rastreio}";
    private String xRcClient = "portal-web/3.4.1";
    private String login;
    private String senha;

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getApiPrefix() {
        return apiPrefix;
    }

    public void setApiPrefix(String apiPrefix) {
        this.apiPrefix = apiPrefix;
    }

    public String getLoginEndpoint() {
        return loginEndpoint;
    }

    public void setLoginEndpoint(String loginEndpoint) {
        this.loginEndpoint = loginEndpoint;
    }

    public String getRenewEndpoint() {
        return renewEndpoint;
    }

    public void setRenewEndpoint(String renewEndpoint) {
        this.renewEndpoint = renewEndpoint;
    }

    public String getEntregasEndpoint() {
        return entregasEndpoint;
    }

    public void setEntregasEndpoint(String entregasEndpoint) {
        this.entregasEndpoint = entregasEndpoint;
    }

    public String getEntregaDetalheEndpoint() {
        return entregaDetalheEndpoint;
    }

    public void setEntregaDetalheEndpoint(String entregaDetalheEndpoint) {
        this.entregaDetalheEndpoint = entregaDetalheEndpoint;
    }

    public String getXRcClient() {
        return xRcClient;
    }

    public void setXRcClient(String xRcClient) {
        this.xRcClient = xRcClient;
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }

    /**
     * Monta a URL completa de um endpoint da API do portal.
     * Exemplo: baseUrl + apiPrefix + entregasEndpoint
     */
    public String url(String caminho) {
        return baseUrl + apiPrefix + caminho;
    }

    public String getFullLoginUrl() {
        return url(loginEndpoint);
    }

    public String getFullRenewUrl() {
        return url(renewEndpoint);
    }

    public String getFullEntregasUrl() {
        return url(entregasEndpoint);
    }

    public String getFullEntregaDetalheUrl(String codigoRastreio) {
        return baseUrl + apiPrefix + entregaDetalheEndpoint.replace("{codigo_rastreio}", codigoRastreio);
    }
}
