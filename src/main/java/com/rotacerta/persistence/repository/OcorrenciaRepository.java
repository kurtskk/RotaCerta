package com.rotacerta.persistence.repository;

import com.rotacerta.persistence.entity.Ocorrencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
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
     * evitando dedup no banco em vez de trazer todos os registros para o Java.
     */
    boolean existsByEntregaCodigoRastreioAndTipoAndDescricaoAndOcorridoEm(
            String entregaCodigoRastreio, String tipo, String descricao, OffsetDateTime ocorridoEm);

    @Modifying
    @Query(
        value = "INSERT INTO ocorrencias (entrega_codigo_rastreio, tipo, descricao, local, ocorrido_em) " +
                "VALUES (?1, ?2, ?3, ?4, ?5) " +
                "ON CONFLICT (entrega_codigo_rastreio, tipo, ocorrido_em) DO NOTHING",
        nativeQuery = true
    )
    void insertOcorrenciaSemDuplicar(
            String entregaCodigoRastreio,
            String tipo,
            String descricao,
            String local,
            OffsetDateTime ocorridoEm);
}
