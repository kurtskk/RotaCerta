package com.rotacerta.web;

import org.springframework.beans.factory.annotation.Value;
import com.rotacerta.collector.EntregaService;
import com.rotacerta.persistence.entity.Entrega;
import com.rotacerta.persistence.repository.EntregaRepository;
import com.rotacerta.persistence.repository.OcorrenciaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/**
 * Controlador da interface web.
 *
 * Consulta EXCLUSIVAMENTE os dados persistidos no banco local.
 * Não depende diretamente do portal externo.
 * Mostra a última sincronização realizada.
 */
@Controller
@RequestMapping("/entregas")
public class EntregaController {

    private final EntregaRepository entregaRepository;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final EntregaService entregaService;

    @Value("${web.page-size-max:100}")
    private int paginaTamanhoMax;

    public EntregaController(EntregaRepository entregaRepository,
                             OcorrenciaRepository ocorrenciaRepository,
                             EntregaService entregaService) {
        this.entregaRepository = entregaRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
        this.entregaService = entregaService;
    }

    /**
     * Listagem de entregas com paginação, filtro por status e busca.
     */
    @GetMapping
    public String listar(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) String tipoBusca,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho,
            Model model) {

        // Aplica teto ao tamanho da página para evitar carregar a tabela inteira
        int tamanhoEfetivo = Math.min(tamanho, paginaTamanhoMax);

        Pageable pageable = PageRequest.of(pagina, tamanhoEfetivo, Sort.by("atualizadoEm").descending());
        Page<Entrega> paginaEntregas;

        if (status != null && !status.isBlank()) {
            paginaEntregas = entregaRepository.findByStatus(status, pageable);
        } else if (busca != null && !busca.isBlank()) {
            if ("rastreio".equals(tipoBusca)) {
                paginaEntregas = entregaRepository.findByCodigoRastreioContainingIgnoreCase(busca, pageable);
            } else if ("nota".equals(tipoBusca)) {
                paginaEntregas = entregaRepository.findByNotaFiscalContainingIgnoreCase(busca, pageable);
            } else if ("destinatario".equals(tipoBusca)) {
                paginaEntregas = entregaRepository.findByDestinatarioNomeContainingIgnoreCase(busca, pageable);
            } else {
                paginaEntregas = entregaRepository.findByCodigoRastreioContainingIgnoreCase(busca, pageable);
            }
        } else {
            paginaEntregas = entregaRepository.findAll(pageable);
        }

        model.addAttribute("entregas", paginaEntregas.getContent());
        model.addAttribute("paginaAtual", paginaEntregas.getNumber());
        model.addAttribute("totalPaginas", paginaEntregas.getTotalPages());
        model.addAttribute("totalElementos", paginaEntregas.getTotalElements());
        model.addAttribute("tamanho", tamanho);
        model.addAttribute("statusSelecionado", status);
        model.addAttribute("busca", busca);
        model.addAttribute("tipoBusca", tipoBusca);
        model.addAttribute("ultimaSincronizacao", entregaService.getUltimaSincronizacao());
        model.addAttribute("ultimaSincronizacaoBrasilia", entregaService.getUltimaSincronizacaoBrasilia());

        return "listagem";
    }

    /**
     * Detalhes de uma entrega com histórico de ocorrências.
     */
    @GetMapping("/{codigoRastreio}")
    public String detalhes(@PathVariable String codigoRastreio, Model model) {
        Entrega entrega = entregaRepository.findByCodigoRastreio(codigoRastreio)
                .orElseThrow(() -> new EntregaNaoEncontradaException("Entrega não encontrada: " + codigoRastreio));

        model.addAttribute("entrega", entrega);
        var ocorrencias = ocorrenciaRepository.findByEntregaCodigoRastreio(codigoRastreio);
        model.addAttribute("ocorrencias", ocorrencias != null ? ocorrencias : java.util.Collections.emptyList());

        return "detalhes";
    }

    /**
     * Informa o status da última sincronização.
     */
    @GetMapping("/sincronizacao")
    public String sincronizacao(Model model) {
        model.addAttribute("ultimaSincronizacao", entregaService.getUltimaSincronizacao());
        model.addAttribute("ultimaSincronizacaoBrasilia", entregaService.getUltimaSincronizacaoBrasilia());
        return "sincronizacao";
    }

    @ExceptionHandler(EntregaNaoEncontradaException.class)
    public String tratarNaoEncontrada(EntregaNaoEncontradaException ex, Model model) {
        model.addAttribute("erro", ex.getMessage());
        return "erro";
    }

    public static class EntregaNaoEncontradaException extends RuntimeException {
        public EntregaNaoEncontradaException(String mensagem) {
            super(mensagem);
        }
    }
}
