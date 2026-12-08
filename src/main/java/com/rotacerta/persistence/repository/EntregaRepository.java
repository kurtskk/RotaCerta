package com.rotacerta.persistence.repository;

import com.rotacerta.persistence.entity.Entrega;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repositório para a entidade Entrega.
 *
 * Fornece consulta paginada e busca por status, além do upsert
 * implícito via save() do JpaRepository (codigo_rastreio é PK).
 */
@Repository
public interface EntregaRepository extends JpaRepository<Entrega, String> {

    Optional<Entrega> findByCodigoRastreio(String codigoRastreio);

    Page<Entrega> findByCodigoRastreioContainingIgnoreCase(String codigoRastreio, Pageable pageable);

    Page<Entrega> findByStatus(String status, Pageable pageable);

    Page<Entrega> findByDestinatarioNomeContainingIgnoreCase(String nome, Pageable pageable);

    Page<Entrega> findByNotaFiscalContainingIgnoreCase(String notaFiscal, Pageable pageable);

    Page<Entrega> findByPedidoClienteContainingIgnoreCase(String pedidoCliente, Pageable pageable);

    @Query("SELECT e FROM Entrega e WHERE e.atualizadoEm > :ultimaSincronizacao ORDER BY e.atualizadoEm")
    List<Entrega> findByAtualizadoEmAfter(@Param("ultimaSincronizacao") LocalDateTime ultimaSincronizacao);

    long countByStatus(String status);

    /**
     * Retorna o maior atualizado_em entre todas as entregas,
     * usado para reconstruir a referência de sincronização após reinício.
     */
    @Query("SELECT MAX(e.atualizadoEm) FROM Entrega e")
    OffsetDateTime findMaxAtualizadoEm();
}
