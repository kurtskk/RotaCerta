package com.rotacerta.persistence.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/**
 * Entidade que representa uma ocorrência de entrega do portal RotaCerta.
 *
 * O histórico é preservado integralmente: ocorrências nunca são apagadas
 * quando uma entrega é atualizada. A dedup usa chave composta pois o portal
 * não fornece identificador próprio para ocorrências.
 */
@Entity
@Table(name = "ocorrencias",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = {
            "entrega_codigo_rastreio", "tipo", "descricao", "ocorrido_em"
        })
    })
public class Ocorrencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entrega_codigo_rastreio", nullable = false, length = 50)
    private String entregaCodigoRastreio;

    @Column(name = "tipo", length = 50, nullable = false)
    private String tipo;

    @Column(name = "descricao", length = 1000)
    private String descricao;

    @Column(name = "local", length = 200)
    private String local;

    @Column(name = "ocorrido_em", nullable = false)
    private OffsetDateTime ocorridoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entrega_codigo_rastreio", insertable = false, updatable = false)
    private Entrega entrega;

    public Ocorrencia() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEntregaCodigoRastreio() {
        return entregaCodigoRastreio;
    }

    public void setEntregaCodigoRastreio(String entregaCodigoRastreio) {
        this.entregaCodigoRastreio = entregaCodigoRastreio;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getLocal() {
        return local;
    }

    public void setLocal(String local) {
        this.local = local;
    }

    public OffsetDateTime getOcorridoEm() {
        return ocorridoEm;
    }

    public void setOcorridoEm(OffsetDateTime ocorridoEm) {
        this.ocorridoEm = ocorridoEm;
    }

    /**
     * Retorna a data da ocorrência formatada no fuso de Brasília.
     */
    public String getOcorridoEmBrasilia() {
        if (ocorridoEm == null) return null;
        return ocorridoEm.atZoneSameInstant(java.time.ZoneId.of("America/Sao_Paulo"))
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", new java.util.Locale("pt", "BR")));
    }

    public Entrega getEntrega() {
        return entrega;
    }

    public void setEntrega(Entrega entrega) {
        this.entrega = entrega;
    }
}
