package com.rotacerta;

import com.rotacerta.collector.EntregaService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Classe principal da aplicação de integração RotaCerta.
 *
 * Arquitetura:
 * - Coletor: PortalAuthService + PortalClient (comunicação com o portal)
 * - Persistência: EntregaService + repositórios JPA (banco próprio)
 * - Interface: EntregaController + Thymeleaf (consulta apenas ao banco local)
 */
@SpringBootApplication(scanBasePackages = "com.rotacerta")
@EnableScheduling
public class RotacertaApplication {

    private static final Logger log = LoggerFactory.getLogger(RotacertaApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(RotacertaApplication.class, args);
    }

    /**
     * Na primeira execução com banco vazio, dispara a carga inicial.
     * Isso permite que a aplicação funcione do zero sem depender de dados
     * previamente inseridos manualmente.
     *
     * Se as credenciais do portal não estiverem configuradas, a carga inicial
     * é pulada com um aviso (a aplicação continua rodando para consulta ao
     * banco local, que pode ser populado posteriormente).
     */
    @Bean
    CommandLineRunner inicializacao(EntregaService entregaService) {
        return args -> {
            long total = entregaService.contarEntregas();
            if (total == 0) {
                log.info("Banco vazio. Tentando carga inicial do portal RotaCerta...");
                try {
                    entregaService.cargaInicial();
                    log.info("Carga inicial concluída.");
                } catch (Exception e) {
                    log.error("AVISO: Carga inicial falhou - {}", e.getMessage(), e);
                    log.error("       Configure PORTAL_LOGIN e PORTAL_SENHA no .env e reinicie a aplicação.");
                    log.error("       A interface web permanece disponível para consulta ao banco local.");
                }
            } else {
                log.info("Banco já possui {} entregas. Pulando carga inicial.", total);
            }
        };
    }

    @Bean
    WebMvcConfigurer viewController() {
        return new WebMvcConfigurer() {
            @Override
            public void addViewControllers(ViewControllerRegistry registry) {
                // Redirect da raiz para a listagem de entregas
                registry.addRedirectViewController("/", "/entregas");
            }
        };
    }
}
