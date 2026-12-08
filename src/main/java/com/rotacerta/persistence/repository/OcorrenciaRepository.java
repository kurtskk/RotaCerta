package com.rotacerta.persistence.repository;

import com.rotacerta.persistence.entity.Ocorrencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.time.OffsetDateTime;

/**
 * Repositório para a entidade Ocorrencia.
 *
 * Ocorrências são inseridas apenas (append-only) com dedup por
 * chave composta (entrega + tipo + descricao + ocorrido_em).
 */
@Repository
public interface OcorrenciaRepository extends JpaRepository<Ocorrencia, Long> {

    List<Ocorrencia> findByEntregaCodigoRastreio(String entregaCodigoRastreio);

    /**
     * Verifica se já existe uma ocorrência com a chave composta,
     * evitando dedup no banco em vez de trazer todos para o Java.
     */
    boolean existsByEntregaCodigoRastreioAndTipoAndDescricaoAndOcorridoEm(
            String entregaCodigoRastreio, String tipo, String descricao, OffsetDateTime ocorridoEm);

    @Query("SELECT COUNT(o) FROM Ocorrencia o WHERE o.entregaCodigoRastreio = :codigoRastreio")
    long countByEntrega(@Param("codigoRastreio") String codigoRastreio);
}
