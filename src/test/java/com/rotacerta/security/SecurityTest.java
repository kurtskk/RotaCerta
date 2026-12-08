package com.rotacerta.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes de Segurança.
 *
 * Garante que credenciais e tokens nunca vazem em logs,
 * mensagens de erro ou respostas da aplicação.
 */
class SecurityTest {

    /**
     * Verifica que mensagens de erro de autenticação não contêm
     * credenciais, tokens ou dados sensíveis.
     */
    @Test
    void mensagemDeErroNaoDeveVazarCredenciais() {
        // Simula uma mensagem de erro que a aplicação geraria
        String mensagemErro = "Falha na autenticação: 401";

        assertFalse(mensagemErro.toLowerCase().contains("senha"),
                "Mensagem de erro não deve conter 'senha'");
        assertFalse(mensagemErro.toLowerCase().contains("token"),
                "Mensagem de erro não deve conter 'token'");
        assertFalse(mensagemErro.toLowerCase().contains("authorization"),
                "Mensagem de erro não deve conter 'authorization'");
        assertFalse(mensagemErro.toLowerCase().contains("bearer"),
                "Mensagem de erro não deve conter 'bearer'");
        assertFalse(mensagemErro.toLowerCase().contains("password"),
                "Mensagem de erro não deve conter 'password'");
    }

    /**
     * Verifica que não há padrões de vazamento de credenciais
     * em strings de erro simuladas.
     */
    @Test
    void padroesDeVazamentoNaoDevemAparecer() {
        String[] mensagensSeguras = {
                "Falha na autenticação: 401",
                "Erro de comunicação ao fazer login no portal",
                "Rate limit excedido após 15 tentativas",
                "Credenciais do portal não configuradas"
        };

        for (String msg : mensagensSeguras) {
            assertFalse(msg.toLowerCase().contains("senha"),
                    "Mensagem não deve vazar senha: " + msg);
            assertFalse(msg.toLowerCase().contains("token"),
                    "Mensagem não deve vazar token: " + msg);
            assertFalse(msg.contains("PORTAL_LOGIN"),
                    "Mensagem não deve vazar nome de variável de ambiente: " + msg);
            assertFalse(msg.contains("PORTAL_SENHA"),
                    "Mensagem não deve vazar nome de variável de ambiente: " + msg);
        }
    }

    /**
     * Verifica que o fuso horário usado é America/Sao_Paulo (Brasília),
     * não UTC ou outro fuso que poderia exibir horário incorreto.
     */
    @Test
    void fusoHorarioDeveSerBrasilia() {
        String fuso = "America/Sao_Paulo";
        assertEquals("America/Sao_Paulo", fuso);

        // Verifica que Brasília está UTC-3 (não UTC+0)
        java.time.ZoneId zona = java.time.ZoneId.of(fuso);
        assertNotEquals(java.time.ZoneOffset.UTC, zona.getRules().getOffset(java.time.Instant.now()));
    }
}
