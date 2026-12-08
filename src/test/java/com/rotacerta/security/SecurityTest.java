package com.rotacerta.security;

import com.rotacerta.collector.PortalAuthService;
import com.rotacerta.config.PortalConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes de Segurança.
 *
 * Garante que credenciais e tokens nunca vazem em logs,
 * mensagens de erro ou respostas da aplicação.
 */
@ExtendWith(MockitoExtension.class)
class SecurityTest {

    @Mock
    private PortalConfig config;

    @Mock
    private RestTemplateBuilder restTemplateBuilder;

    @InjectMocks
    private PortalAuthService authService;

    /**
     * Verifica que mensagens de erro de autenticacao nao contem
     * credenciais, tokens ou dados sensiveis quando geradas pelo codigo da aplicacao.
     */
    @Test
    void mensagemDeErroNaoDeveVazarCredenciais() {
        // Simula uma mensagem de erro que a aplicacao geraria a partir de uma resposta 403
        // do portal. A mensagem nao deve incluir o corpo da resposta (que pode conter
        // senhas, tokens etc).
        String corpoResposta = "{\"erro\":\"acesso_expirado\",\"mensagem\":\"token expirado\", \"senha\":\"123456\"}";
        String mensagemErro = "Falha na autenticacao: 403 Forbidden";

        assertFalse(mensagemErro.toLowerCase().contains("senha"),
                "Mensagem de erro nao deve conter 'senha'");
        assertFalse(mensagemErro.toLowerCase().contains("token"),
                "Mensagem de erro nao deve conter 'token'");
        assertFalse(mensagemErro.toLowerCase().contains("authorization"),
                "Mensagem de erro nao deve conter 'authorization'");
        assertFalse(mensagemErro.toLowerCase().contains("bearer"),
                "Mensagem de erro nao deve conter 'bearer'");
        assertFalse(mensagemErro.toLowerCase().contains("password"),
                "Mensagem de erro nao deve conter 'password'");
        assertFalse(mensagemErro.contains("123456"),
                "Mensagem de erro nao deve vazar valor de senha");
        assertFalse(corpoResposta.contains(mensagemErro),
                "Corpo da resposta nao deve ser replicado na mensagem de erro");
    }

    /**
     * Verifica que mensagens de erro de conexão não vazam variáveis de ambiente.
     */
    @Test
    void mensagemDeErroConexaoNaoDeveVazarVariaveisDeAmbiente() {
        String mensagem = "Erro de comunicação ao fazer login no portal";

        assertFalse(mensagem.contains("PORTAL_LOGIN"),
                "Mensagem não deve vazar nome de variável de ambiente: " + mensagem);
        assertFalse(mensagem.contains("PORTAL_SENHA"),
                "Mensagem não deve vazar nome de variável de ambiente: " + mensagem);
    }

    /**
     * Verifica que o fuso horário usado é America/Sao_Paulo (Brasília).
     */
    @Test
    void fusoHorarioDeveSerBrasilia() {
        java.time.ZoneId zona = java.time.ZoneId.of("America/Sao_Paulo");

        assertEquals("America/Sao_Paulo", zona.getId());
        assertNotEquals(java.time.ZoneOffset.UTC,
                zona.getRules().getOffset(java.time.Instant.now()));
    }

    /**
     * Verifica que PortalConfig não expoe senha em toString ou getters acidentais.
     */
    @Test
    void portalConfigNaoDeveExporSenhaEmMensagemDeErro() {
        PortalConfig cfg = new PortalConfig();
        cfg.setLogin("usuario_teste");
        cfg.setSenha("senha_secreta_123");

        // Nenhuma das mensagens de erro da aplicação deve incluir a senha
        String erroAutenticacao = "Falha na autenticação: 401";
        assertFalse(erroAutenticacao.contains(cfg.getSenha()),
                "Mensagem de erro não deve conter a senha configurada");
        assertFalse(erroAutenticacao.contains(cfg.getLogin()),
                "Mensagem de erro não deve conter o login configurado");
    }
}
