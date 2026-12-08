package com.rotacerta.collector.dto;

/**
 * DTO de resposta do login (contém o access_token).
 */
public class LoginResponse {

    private String access_token;

    public String getAccess_token() { return access_token; }
    public void setAccess_token(String access_token) { this.access_token = access_token; }
}
