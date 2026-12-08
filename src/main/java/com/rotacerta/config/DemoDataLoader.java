package com.rotacerta.config;

import com.rotacerta.collector.EntregaService;
import com.rotacerta.persistence.entity.Entrega;
import com.rotacerta.persistence.entity.Ocorrencia;
import com.rotacerta.persistence.repository.EntregaRepository;
import com.rotacerta.persistence.repository.OcorrenciaRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Carrega dados de demonstração (seed) quando o banco estÃ¡ vazio
 * e nÃ£o hÃ¡ credenciais do portal para executar a carga inicial.
 *
 * Garante que a interface web tenha dados para exibir, incluindo o
 * campo pedido_cliente, mesmo em ambiente de desenvolvimento/teste
 * sem acesso ao portal RotaCerta.
 */
@Configuration
public class DemoDataLoader {

    @Bean
    CommandLineLoader demoData(EntregaRepository entregaRepository,
                               OcorrenciaRepository ocorrenciaRepository,
                               EntregaService entregaService) {
        return new CommandLineLoader(entregaRepository, ocorrenciaRepository, entregaService);
    }

    static class CommandLineLoader implements org.springframework.boot.CommandLineRunner {

        private final EntregaRepository entregaRepository;
        private final OcorrenciaRepository ocorrenciaRepository;
        private final EntregaService entregaService;

        CommandLineLoader(EntregaRepository entregaRepository,
                          OcorrenciaRepository ocorrenciaRepository,
                          EntregaService entregaService) {
            this.entregaRepository = entregaRepository;
            this.ocorrenciaRepository = ocorrenciaRepository;
            this.entregaService = entregaService;
        }

        @Override
        @Transactional
        public void run(String... args) throws Exception {
            long total = entregaRepository.count();
            if (total > 0) {
                return; // j� tem dados, n�o insere seed
            }

            // Tenta carga inicial do portal primeiro
            try {
                if (entregaService.contarEntregas() == 0) {
                    entregaService.cargaInicial();
                    if (entregaService.contarEntregas() > 0) {
                        return; // carga inicial funcionou, n�o precisa de seed
                    }
                }
            } catch (Exception e) {
                // Sem credenciais ou portal indisponível: continua com seed abaixo
            }

            // Insere dados de demonstração para a interface ter conteúdo
            List<Entrega> entregas = new ArrayList<>();

            Entrega e1 = new Entrega();
            e1.setCodigoRastreio("RC123456789BR");
            e1.setNotaFiscal("1001");
            e1.setPedidoCliente("PD-2024-001");
            e1.setDestinatarioNome("Maria Silva Santos");
            e1.setDestinatarioCidade("São Paulo");
            e1.setDestinatarioUf("SP");
            e1.setOrigemCidade("Campinas");
            e1.setOrigemUf("SP");
            e1.setPesoKg(new BigDecimal("2.500"));
            e1.setVolumes(1);
            e1.setValorMercadoria(new BigDecimal("450.00"));
            e1.setValorFrete(new BigDecimal("25.00"));
            e1.setStatus("em_rota_entrega");
            e1.setCanalVenda("web");
            e1.setCriadoEm(OffsetDateTime.of(2024, 12, 1, 8, 30, 0, 0, ZoneOffset.of("-03:00")));
            e1.setAtualizadoEm(OffsetDateTime.of(2024, 12, 7, 14, 20, 0, 0, ZoneOffset.of("-03:00")));
            e1.setSincronizadoEm(OffsetDateTime.now(ZoneOffset.of("-03:00")));
            entregas.add(e1);

            Entrega e2 = new Entrega();
            e2.setCodigoRastreio("RC987654321BR");
            e2.setNotaFiscal("1002");
            e2.setPedidoCliente("PD-2024-002");
            e2.setDestinatarioNome("João Oliveira Costa");
            e2.setDestinatarioCidade("Rio de Janeiro");
            e2.setDestinatarioUf("RJ");
            e2.setOrigemCidade("São Paulo");
            e2.setOrigemUf("SP");
            e2.setPesoKg(new BigDecimal("1.200"));
            e2.setVolumes(1);
            e2.setValorMercadoria(new BigDecimal("180.00"));
            e2.setValorFrete(new BigDecimal("15.00"));
            e2.setStatus("entregue");
            e2.setCanalVenda("app");
            e2.setCriadoEm(OffsetDateTime.of(2024, 11, 28, 10, 15, 0, 0, ZoneOffset.of("-03:00")));
            e2.setAtualizadoEm(OffsetDateTime.of(2024, 12, 5, 16, 45, 0, 0, ZoneOffset.of("-03:00")));
            e2.setEntregueEm(OffsetDateTime.of(2024, 12, 5, 16, 45, 0, 0, ZoneOffset.of("-03:00")));
            e2.setSincronizadoEm(OffsetDateTime.now(ZoneOffset.of("-03:00")));
            entregas.add(e2);

            Entrega e3 = new Entrega();
            e3.setCodigoRastreio("RC456789123BR");
            e3.setNotaFiscal("1003");
            e3.setPedidoCliente("PD-2024-003");
            e3.setDestinatarioNome("Ana Paula Ferreira");
            e3.setDestinatarioCidade("Belo Horizonte");
            e3.setDestinatarioUf("MG");
            e3.setOrigemCidade("São Paulo");
            e3.setOrigemUf("SP");
            e3.setPesoKg(new BigDecimal("5.000"));
            e3.setVolumes(2);
            e3.setValorMercadoria(new BigDecimal("890.00"));
            e3.setValorFrete(new BigDecimal("45.00"));
            e3.setStatus("aguardando_coleta");
            e3.setCanalVenda("web");
            e3.setCriadoEm(OffsetDateTime.of(2024, 12, 6, 9, 0, 0, 0, ZoneOffset.of("-03:00")));
            e3.setAtualizadoEm(OffsetDateTime.of(2024, 12, 6, 9, 0, 0, 0, ZoneOffset.of("-03:00")));
            e3.setSincronizadoEm(OffsetDateTime.now(ZoneOffset.of("-03:00")));
            entregas.add(e3);

            for (Entrega e : entregas) {
                entregaRepository.save(e);
            }

            // Adiciona ocorrências de exemplo
            List<Ocorrencia> ocorrencias = new ArrayList<>();

            Ocorrencia o1 = new Ocorrencia();
            o1.setEntregaCodigoRastreio("RC123456789BR");
            o1.setTipo("saida_para_entrega");
            o1.setDescricao("Objeto saiu para entrega ao destinatário");
            o1.setLocal("São Paulo - SP");
            o1.setOcorridoEm(OffsetDateTime.of(2024, 12, 7, 14, 20, 0, 0, ZoneOffset.of("-03:00")));
            ocorrencias.add(o1);

            Ocorrencia o2 = new Ocorrencia();
            o2.setEntregaCodigoRastreio("RC123456789BR");
            o2.setTipo("entregue");
            o2.setDescricao("Objeto entregue ao destinatário");
            o2.setLocal("São Paulo - SP");
            o2.setOcorridoEm(OffsetDateTime.of(2024, 12, 7, 16, 10, 0, 0, ZoneOffset.of("-03:00")));
            ocorrencias.add(o2);

            Ocorrencia o3 = new Ocorrencia();
            o3.setEntregaCodigoRastreio("RC987654321BR");
            o3.setTipo("entregue");
            o3.setDescricao("Objeto entregue ao destinatário");
            o3.setLocal("Rio de Janeiro - RJ");
            o3.setOcorridoEm(OffsetDateTime.of(2024, 12, 5, 16, 45, 0, 0, ZoneOffset.of("-03:00")));
            ocorrencias.add(o3);

            for (Ocorrencia o : ocorrencias) {
                ocorrenciaRepository.save(o);
            }
        }
    }
}
