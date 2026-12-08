package com.rotacerta.web;

import com.rotacerta.collector.EntregaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Controlador para operações de sincronização manuais.
 *
 * Permite forçar uma sincronização completa via HTTP POST,
 * útil quando o usuário quer atualizar os dados imediatamente
 * sem esperar a sincronização automática agendada.
 */
@RestController
@RequestMapping("/api/sync")
public class SyncController {

    private static final Logger log = LoggerFactory.getLogger(SyncController.class);

    private final EntregaService entregaService;

    public SyncController(EntregaService entregaService) {
        this.entregaService = entregaService;
    }

    /**
     * Força uma sincronização completa com o portal RotaCerta.
     *
     * Se o banco estiver vazio, executa carga inicial (todas as páginas).
     * Se já houver dados, executa sincronização incremental.
     *
     * A operação pode demorar dependendo da quantidade de páginas
     * e do rate limit do portal.
     *
     * @return mapa com status e mensagem
     */
    @PostMapping("/forcar")
    public ResponseEntity<Map<String, Object>> forcarSincronizacao() {
        Map<String, Object> response = new HashMap<>();
        try {
            entregaService.forcarSincronizacaoCompleta();
            response.put("status", "sucesso");
            response.put("mensagem", "Sincronização concluída com sucesso");
            response.put("totalEntregas", entregaService.contarEntregas());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Erro na sincronização forçada: {}", e.getMessage(), e);
            response.put("status", "erro");
            response.put("mensagem", "Erro na sincronização. Verifique os logs da aplicação.");
            return ResponseEntity.internalServerError().body(response);
        }
    }

    /**
     * Retorna o status atual da sincronização.
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> statusSincronizacao() {
        Map<String, Object> response = new HashMap<>();
        response.put("totalEntregas", entregaService.contarEntregas());
        response.put("ultimaSincronizacao", entregaService.getUltimaSincronizacaoBrasilia());
        return ResponseEntity.ok(response);
    }
}
