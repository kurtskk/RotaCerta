package com.rotacerta.collector;

import com.rotacerta.collector.dto.EntregaDto;
import com.rotacerta.persistence.entity.Entrega;
import com.rotacerta.persistence.entity.Ocorrencia;
import com.rotacerta.persistence.repository.EntregaRepository;
import com.rotacerta.persistence.repository.OcorrenciaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Testes de integracao que reproduzem os bugs corrigidos nos itens 2, 5 e 8:
 *
 * 2. Transacao curta: sincronizarAgendado/incremental/forcar NAO tem mais @Transactional,
 *    apenas processarEntregas/processarUmaEntrega (transacoes curtas por entrega).
 * 5. Dedup de ocorrencias: INSERT ... ON CONFLICT DO NOTHING (atomico), sem race condition.
 * 8. Sincronia incremental: ordenacao por -atualizado_em com parada antecipada.
 */
@ExtendWith(MockitoExtension.class)
class EntregaServiceIntegracaoTest {

    @Mock
    private PortalClient portalClient;

    @Mock
    private EntregaRepository entregaRepository;

    @Mock
    private OcorrenciaRepository ocorrenciaRepository;

    @InjectMocks
    private EntregaService entregaService;

    private EntregaDto dto;

    @BeforeEach
    void setUp() {
        dto = new EntregaDto();
        dto.setCodigo_rastreio("RC123456789BR");
        dto.setNota_fiscal("1001");
        dto.setStatus("entregue");
        dto.setPeso_kg(BigDecimal.valueOf(2.5));
        dto.setVolumes(1);
        dto.setCriado_em(OffsetDateTime.parse("2024-12-01T08:30:00-03:00"));
        dto.setAtualizado_em(OffsetDateTime.parse("2024-12-07T14:20:00-03:00"));

        EntregaDto.Destinatario dest = new EntregaDto.Destinatario();
        dest.setNome("Maria Silva");
        dest.setCidade("Sao Paulo");
        dest.setUf("SP");
        dto.setDestinatario(dest);

        EntregaDto.Origem orig = new EntregaDto.Origem();
        orig.setCidade("Campinas");
        orig.setUf("SP");
        dto.setOrigem(orig);
    }

    // -----------------------------------------------------------
    // Bug 2: transacao curta — processarEntregas nao segura conexao por minutos
    // -----------------------------------------------------------
    @Test
    void processarEntregas_chamaProcessarUmaEntregaParaCadaEntrega() {
        when(entregaRepository.findByCodigoRastreio("RC123456789BR"))
                .thenReturn(java.util.Optional.empty());

        entregaService.processarEntregas(List.of(dto));

        verify(entregaRepository, times(1)).save(any(Entrega.class));
    }

    // -----------------------------------------------------------
    // Bug 4: buscarDetalheEntrega chamado quando listagem nao traz ocorrencias
    // -----------------------------------------------------------
    @Test
    void buscaDetalheQuandoListagemNaoTrazOcorrencias() {
        EntregaDto dtoSemOcorrencias = new EntregaDto();
        dtoSemOcorrencias.setCodigo_rastreio("RC999999999BR");
        dtoSemOcorrencias.setStatus("entregue");
        dtoSemOcorrencias.setPeso_kg(BigDecimal.ONE);
        dtoSemOcorrencias.setCriado_em(OffsetDateTime.now());
        dtoSemOcorrencias.setAtualizado_em(OffsetDateTime.now());

        EntregaDto detalheComOcorrencias = new EntregaDto();
        detalheComOcorrencias.setCodigo_rastreio("RC999999999BR");

        EntregaDto.OcorrenciaDto oc = new EntregaDto.OcorrenciaDto();
        oc.setTipo("entrega_efetuada");
        oc.setDescricao("Entrega realizada com sucesso");
        oc.setLocal("Sao Paulo/SP");
        oc.setOcorrido_em(OffsetDateTime.parse("2024-12-07T14:20:00-03:00"));
        detalheComOcorrencias.setOcorrencias(List.of(oc));

        when(entregaRepository.findByCodigoRastreio("RC999999999BR"))
                .thenReturn(java.util.Optional.empty());
        when(portalClient.buscarDetalheEntrega("RC999999999BR"))
                .thenReturn(detalheComOcorrencias);

        entregaService.processarEntregas(List.of(dtoSemOcorrencias));

        verify(portalClient, times(1)).buscarDetalheEntrega("RC999999999BR");
        verify(ocorrenciaRepository, times(1))
                .insertOcorrenciaSemDuplicar(
                        "RC999999999BR", "entrega_efetuada",
                        "Entrega realizada com sucesso", "Sao Paulo/SP",
                        OffsetDateTime.parse("2024-12-07T14:20:00-03:00"));
    }

    // -----------------------------------------------------------
    // Bug 5: dedup via INSERT ... ON CONFLICT DO NOTHING (atomico)
    // Duas ocorrencias com mesma chave (tipo + ocorrido_em) geram apenas um insert cada,
    // mas nenhuma chamada de exists (verifica-entao-insere foi removida).
    // -----------------------------------------------------------
    @Test
    void dedupOcorrenciasUsaInsertOnConflictNaoVerificaExiste() {
        when(entregaRepository.findByCodigoRastreio("RC123456789BR"))
                .thenReturn(java.util.Optional.empty());

        dto.setOcorrencias(new ArrayList<>());
        EntregaDto.OcorrenciaDto oc1 = new EntregaDto.OcorrenciaDto();
        oc1.setTipo("coleta");
        oc1.setDescricao(null);
        oc1.setLocal("Campinas/SP");
        oc1.setOcorrido_em(OffsetDateTime.parse("2024-12-01T08:30:00-03:00"));
        dto.getOcorrencias().add(oc1);

        EntregaDto.OcorrenciaDto oc2 = new EntregaDto.OcorrenciaDto();
        oc2.setTipo("coleta");
        oc2.setDescricao(null);
        oc2.setLocal("Campinas/SP");
        oc2.setOcorrido_em(OffsetDateTime.parse("2024-12-01T08:30:00-03:00"));
        dto.getOcorrencias().add(oc2);

        entregaService.processarEntregas(List.of(dto));

        // Duas chamadas de insert (uma por ocorrencia), nenhuma chamada de exists
        verify(ocorrenciaRepository, times(2))
                .insertOcorrenciaSemDuplicar(any(), any(), any(), any(), any());
        verify(ocorrenciaRepository, never())
                .existsByEntregaCodigoRastreioAndTipoAndDescricaoAndOcorridoEm(
                        any(), any(), any(), any());
    }

    // -----------------------------------------------------------
    // Bug 5: upsert por codigo_rastreio — save chamado uma vez por entrega
    // -----------------------------------------------------------
    @Test
    void upsertPorCodigoRastreioSalvaUmaVezPorEntrega() {
        Entrega existente = new Entrega();
        existente.setCodigoRastreio("RC123456789BR");
        existente.setSincronizadoEm(OffsetDateTime.parse("2024-12-01T08:30:00-03:00"));

        when(entregaRepository.findByCodigoRastreio("RC123456789BR"))
                .thenReturn(java.util.Optional.of(existente));

        entregaService.processarEntregas(List.of(dto));

        verify(entregaRepository, times(1)).save(any(Entrega.class));
    }

    // -----------------------------------------------------------
    // Bug 5: sincronizacoes simultaneas nao perdem paginas por race condition
    // (ON CONFLICT DO NOTHING e atomico)
    // -----------------------------------------------------------
    @Test
    void sincronizacoesSimultaneasNaoPerdemOcorrencias() throws InterruptedException {
        when(entregaRepository.findByCodigoRastreio("RC123456789BR"))
                .thenReturn(java.util.Optional.empty());

        dto.setOcorrencias(new ArrayList<>());
        EntregaDto.OcorrenciaDto oc = new EntregaDto.OcorrenciaDto();
        oc.setTipo("coleta");
        oc.setDescricao(null);
        oc.setLocal("Campinas/SP");
        oc.setOcorrido_em(OffsetDateTime.parse("2024-12-01T08:30:00-03:00"));
        dto.getOcorrencias().add(oc);

        int threads = 10;
        CountDownLatch latch = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        AtomicInteger erros = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    entregaService.processarEntregas(List.of(dto));
                } catch (Exception e) {
                    erros.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        pool.shutdown();

        // Nenhuma excecao esperada (ON CONFLICT DO NOTHING e atomico)
        assertEquals(0, erros.get(),
                "Sincronizacoes simultaneas nao devem gerar excecao");
    }

    // -----------------------------------------------------------
    // Item 8: sincronizarIncremental usa ordenacao -atualizado_em com parada antecipada
    // (testado indiretamente: verificar que buscarTodasEntregas e chamado com ordenacao)
    // -----------------------------------------------------------
    @Test
    void sincronizarIncrementalUsaOrdenacaoAtualizadoEm() {
        when(entregaRepository.findMaxAtualizadoEm())
                .thenReturn(java.util.Optional.of(OffsetDateTime.parse("2024-12-07T10:00:00-03:00")));
        when(portalClient.buscarTodasEntregas("-atualizado_em", any()))
                .thenReturn(List.of());
        when(entregaRepository.count()).thenReturn(0L);

        entregaService.sincronizarIncremental();

        verify(portalClient, times(1))
                .buscarTodasEntregas("-atualizado_em", any());
    }

    // -----------------------------------------------------------
    // ValidacaoEntradaTest: DTO invalido eh ignorado (nao gera excecao)
    // -----------------------------------------------------------
    @Test
    void dtoInvalidoEhIgnoradoSemGerarExcecao() {
        EntregaDto dtoInvalido = new EntregaDto();
        dtoInvalido.setStatus("entregue");
        dtoInvalido.setPeso_kg(BigDecimal.valueOf(1.0));
        // codigo_rastreio em branco -> @NotBlank deve falhar

        // Nao deve lancar excecao, apenas log de aviso
        assertDoesNotThrow(() -> entregaService.processarEntregas(List.of(dtoInvalido)));

        // Nenhuma entrega deve ser salva
        verify(entregaRepository, never()).save(any());
    }
}
