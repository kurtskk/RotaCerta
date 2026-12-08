package com.rotacerta.collector;

import com.rotacerta.collector.dto.EntregaDto;
import com.rotacerta.collector.dto.EntregasPageDto;
import com.rotacerta.persistence.entity.Entrega;
import com.rotacerta.persistence.repository.EntregaRepository;
import com.rotacerta.persistence.repository.OcorrenciaRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Serviço de sincronização de entregas e ocorrências.
 *
 * Responsabilidades:
 * - Carga inicial: percorre TODAS as páginas do portal e persiste
 * - Sincronização incremental: atualiza entregas modificadas
 * - Upsert por codigo_rastreio (evita duplicidade)
 * - Ocorrências append-only: nunca apaga, dedup por chave composta
 * - Resiliência a rate limit: retry com backoff exponencial, pausa maior entre páginas
 *
 * Sincronização constante:
 * - Roda a cada 1 minuto (configurável)
 * - Endpoint manual disponível via {@link SyncController}
 */
@Service
public class EntregaService {

    private final PortalClient portalClient;
    private final EntregaRepository entregaRepository;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final Validator validator;

    private final ApplicationContext applicationContext;

    private OffsetDateTime ultimaSincronizacao;

    private static final Logger log = LoggerFactory.getLogger(EntregaService.class);

    public EntregaService(PortalClient portalClient,
                          EntregaRepository entregaRepository,
                          OcorrenciaRepository ocorrenciaRepository,
                          Validator validator,
                          ApplicationContext applicationContext) {
        this.portalClient = portalClient;
        this.entregaRepository = entregaRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
        this.validator = validator;
        this.applicationContext = applicationContext;
    }

    /**
     * Executa a carga inicial: percorre TODAS as páginas de entregas.
     * Cada página é commitada separadamente via processarEntregas() (@Transactional),
     * evitando que uma transação gigante bloqueie o banco ou perca tudo em caso de falha.
     *
     * O PortalClient está configurado com mais tentativas de retry e pausa maior
     * entre páginas para respeitar o rate limit do portal e conseguir completar
     * a carga mesmo que demore mais tempo.
     */
    public void cargaInicial() {
        int pagina = 1;
        int porPagina = 20;
        String ordenar = "-criado_em";

        EntregasPageDto primeira = portalClient.buscarEntregasPagina(pagina, porPagina, ordenar);
        if (primeira == null || primeira.getItens() == null) {
            this.ultimaSincronizacao = OffsetDateTime.now();
            return;
        }

        applicationContext.getBean(EntregaService.class).processarEntregas(primeira.getItens());
        log.info("Página {} processada: {} entregas", pagina, primeira.getItens().size());

        Integer totalPaginas = primeira.getTotal_paginas();
        if (totalPaginas == null || totalPaginas <= 1) {
            this.ultimaSincronizacao = OffsetDateTime.now();
            return;
        }

        for (int p = 2; p <= totalPaginas; p++) {
            EntregasPageDto paginaResult = portalClient.buscarEntregasPagina(p, porPagina, ordenar);
            if (paginaResult != null && paginaResult.getItens() != null) {
                applicationContext.getBean(EntregaService.class).processarEntregas(paginaResult.getItens());
                log.info("Página {} processada: {} entregas", p, paginaResult.getItens().size());
            }
            // Pausa maior entre páginas para respeitar rate limit do portal
            portalClient.aguardarEntrePaginas();
        }

        this.ultimaSincronizacao = OffsetDateTime.now();
        log.info("Carga inicial concluída. Total de páginas: {}", totalPaginas);
    }

    /**
     * Sincronização automática agendada.
     * Roda a cada 1 minuto para buscar entregas novas e modificadas no portal.
     */
    @Scheduled(fixedDelayString = "${collector.sincronizacao-intervalo-ms:60000}", initialDelayString = "${collector.inicial-delay-ms:5000}")
    public void sincronizarAgendado() {
        try {
            log.info("Iniciando sincronização automática agendada...");
            sincronizarIncremental();
            log.info("Sincronização automática concluída.");
        } catch (Exception e) {
            log.error("Erro na sincronização automática: {}", e.getMessage(), e);
        }
    }

    /**
     * Executa sincronização incremental.
     * Busca entregas modificadas e atualiza no banco.
     */
    public void sincronizarIncremental() {
        OffsetDateTime referenciaBase = (ultimaSincronizacao != null)
                ? ultimaSincronizacao
                : recuperarUltimaSincronizacaoDoBanco();

        if (referenciaBase == null) {
            // Primeira sincronização: olhar os últimos 7 dias
            referenciaBase = OffsetDateTime.now().minusDays(7);
        }

        final OffsetDateTime referencia = referenciaBase;

        // Ordena por -atualizado_em e para ao encontrar o primeiro registro antigo,
        // evitando baixar todas as páginas quando poucas entregas mudaram.
        // Atenção: depende do portal aceitar ordenacao por -atualizado_em.
        List<EntregaDto> todas = portalClient.buscarTodasEntregas("-atualizado_em", referencia);

        // Filtra localmente apenas entregas atualizadas após a referência.
        List<EntregaDto> modificadas = todas.stream()
                .filter(dto -> dto.getAtualizado_em() != null && dto.getAtualizado_em().isAfter(referencia))
                .toList();

        log.info("Sincronização incremental: {} entregas baixadas, {} modificadas após {}",
                todas.size(), modificadas.size(), referencia);

        processarEntregas(modificadas);
        this.ultimaSincronizacao = OffsetDateTime.now();
    }

    /**
     * Força uma sincronização completa (carga inicial ou incremental)
     * para ser chamado via endpoint manual.
     */
    public void forcarSincronizacaoCompleta() {
        log.info("Iniciando sincronização completa forçada...");
        if (entregaRepository.count() == 0) {
            cargaInicial();
        } else {
            sincronizarIncremental();
        }
        log.info("Sincronização completa concluída.");
    }

    /**
     * Recupera a última sincronização a partir do banco (maior atualizado_em).
     * Usado quando a variável em memória foi perdida (reinício da aplicação).
     */
    private OffsetDateTime recuperarUltimaSincronizacaoDoBanco() {
        try {
            Optional<OffsetDateTime> max = entregaRepository.findMaxAtualizadoEm();
            if (max.isPresent()) {
                log.info("Última sincronização recuperada do banco: {}", max.get());
                return max.get();
            }
        } catch (Exception e) {
            log.warn("Não foi possível recuperar última sincronização do banco: {}", e.getMessage());
        }
        return null;
    }

    /**
     * Processa uma lista de entregas DTO, fazendo upsert no banco
     * e inserindo ocorrências novas. Commit por lista (por página).
     */
    @Transactional
    public void processarEntregas(List<EntregaDto> entregasDto) {
        if (entregasDto == null || entregasDto.isEmpty()) {
            return;
        }

        for (EntregaDto dto : entregasDto) {
            processarUmaEntrega(dto);
        }
    }

    @Transactional
    void processarUmaEntrega(EntregaDto dto) {
        // Valida o DTO antes de processar (aplica as anotacoes @NotBlank, @NotNull, etc.)
        Set<ConstraintViolation<EntregaDto>> violacoes = validator.validate(dto);
        if (!violacoes.isEmpty()) {
            String campos = violacoes.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .reduce((a, b) -> a + "; " + b)
                    .orElse("");
            log.warn("Entrega invalida ignorada: {}", campos);
            return;
        }

        String codigoRastreio = dto.getCodigo_rastreio();

        // Busca entrega existente no banco
        Entrega existente = entregaRepository.findByCodigoRastreio(codigoRastreio).orElse(null);

        Entrega entrega = mapearDtoParaEntidade(dto);

        if (existente != null) {
            // Atualiza entrega existente (upsert)
            entrega.setSincronizadoEm(existente.getSincronizadoEm() != null
                    ? existente.getSincronizadoEm() : OffsetDateTime.now());
            // Mantém ocorrências existentes (não remove)
            entrega.setOcorrencias(existente.getOcorrencias() != null ? existente.getOcorrencias() : new java.util.ArrayList<>());
        } else {
            entrega.setSincronizadoEm(OffsetDateTime.now());
        }

        Entrega salva = entregaRepository.save(entrega);

        // Processa ocorrências (append-only, dedup por chave composta)
        // Se a listagem do portal não trouxer o campo ocorrencias, busca o
        // detalhe da entrega para completar o histórico.
        List<EntregaDto.OcorrenciaDto> ocorrenciasDto = dto.getOcorrencias();
        if ((ocorrenciasDto == null || ocorrenciasDto.isEmpty()) && salva.getCodigoRastreio() != null) {
            try {
                EntregaDto detalhe = portalClient.buscarDetalheEntrega(salva.getCodigoRastreio());
                ocorrenciasDto = detalhe != null ? detalhe.getOcorrencias() : null;
            } catch (Exception e) {
                log.warn("Não foi possível buscar ocorrências do detalhe da entrega {}: {}",
                        salva.getCodigoRastreio(), e.getMessage());
            }
        }
        processarOcorrencias(salva, ocorrenciasDto);
    }

    private void processarOcorrencias(Entrega entrega, List<EntregaDto.OcorrenciaDto> ocorrenciasDto) {
        if (ocorrenciasDto == null || ocorrenciasDto.isEmpty()) {
            return;
        }

        for (EntregaDto.OcorrenciaDto dto : ocorrenciasDto) {
            // INSERT ... ON CONFLICT DO NOTHING: atômico, sem race condition
            ocorrenciaRepository.insertOcorrenciaSemDuplicar(
                    entrega.getCodigoRastreio(),
                    dto.getTipo(),
                    dto.getDescricao(),
                    dto.getLocal(),
                    dto.getOcorrido_em());
        }
    }

    Entrega mapearDtoParaEntidade(EntregaDto dto) {
        Entrega e = new Entrega();
        e.setCodigoRastreio(dto.getCodigo_rastreio());
        e.setNotaFiscal(dto.getNota_fiscal());
        e.setPedidoCliente(dto.getPedido_cliente());
        if (dto.getDestinatario() != null) {
            e.setDestinatarioNome(dto.getDestinatario().getNome());
            e.setDestinatarioCidade(dto.getDestinatario().getCidade());
            e.setDestinatarioUf(dto.getDestinatario().getUf());
        }
        if (dto.getOrigem() != null) {
            e.setOrigemCidade(dto.getOrigem().getCidade());
            e.setOrigemUf(dto.getOrigem().getUf());
        }
        e.setPesoKg(dto.getPeso_kg());
        e.setVolumes(dto.getVolumes());
        e.setValorMercadoria(dto.getValor_mercadoria());
        e.setValorFrete(dto.getValor_frete());
        e.setStatus(dto.getStatus());
        e.setPrevisaoEntrega(dto.getPrevisao_entrega());
        e.setEntregueEm(dto.getEntregue_em());
        e.setCriadoEm(dto.getCriado_em());
        e.setAtualizadoEm(dto.getAtualizado_em());
        e.setCanalVenda(dto.getCanal_venda());

        if (dto.getUltima_ocorrencia() != null) {
            e.setUltimaOcorrenciaTipo(dto.getUltima_ocorrencia().getTipo());
            e.setUltimaOcorrenciaDescricao(dto.getUltima_ocorrencia().getDescricao());
            e.setUltimaOcorrenciaLocal(dto.getUltima_ocorrencia().getLocal());
            e.setUltimaOcorrenciaOcorridoEm(dto.getUltima_ocorrencia().getOcorrido_em());
        }

        return e;
    }

    public OffsetDateTime getUltimaSincronizacao() {
        return ultimaSincronizacao;
    }

    /**
     * Retorna a última sincronização formatada no fuso de Brasília.
     */
    public String getUltimaSincronizacaoBrasilia() {
        if (ultimaSincronizacao == null) return null;
        return ultimaSincronizacao.atZoneSameInstant(java.time.ZoneId.of("America/Sao_Paulo"))
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", new java.util.Locale("pt", "BR")));
    }

    /**
     * Retorna o total de entregas persistidas no banco local.
     * Usado para decidir se a carga inicial deve ser executada.
     */
    public long contarEntregas() {
        return entregaRepository.count();
    }
}
