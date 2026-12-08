package com.rotacerta.persistence.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entidade que representa uma entrega do portal RotaCerta.
 *
 * Os campos refletem exatamente os dados retornados pelo portal,
 * sem tradução de status. A data de sincronização local (sincronizado_em)
 * é distinta da data de atualização informada pelo portal (atualizado_em).
 */
@Entity
@Table(name = "entregas", uniqueConstraints = {
    @UniqueConstraint(columnNames = "codigo_rastreio")
})
public class Entrega {

    @Id
    @Column(name = "codigo_rastreio", nullable = false, length = 50)
    private String codigoRastreio;

    @Column(name = "nota_fiscal", length = 50)
    private String notaFiscal;

    @Column(name = "pedido_cliente", length = 50)
    private String pedidoCliente;

    @Column(name = "destinatario_nome", length = 200)
    private String destinatarioNome;

    @Column(name = "destinatario_cidade", length = 100)
    private String destinatarioCidade;

    @Column(name = "destinatario_uf", length = 2)
    private String destinatarioUf;

    @Column(name = "origem_cidade", length = 100)
    private String origemCidade;

    @Column(name = "origem_uf", length = 2)
    private String origemUf;

    @Column(name = "peso_kg", precision = 10, scale = 3)
    private BigDecimal pesoKg;

    @Column(name = "volumes")
    private Integer volumes;

    @Column(name = "valor_mercadoria", precision = 12, scale = 2)
    private BigDecimal valorMercadoria;

    @Column(name = "valor_frete", precision = 12, scale = 2)
    private BigDecimal valorFrete;

    @Column(name = "status", length = 50, nullable = false)
    private String status;

    @Column(name = "previsao_entrega")
    private LocalDate previsaoEntrega;

    @Column(name = "entregue_em")
    private OffsetDateTime entregueEm;

    @Column(name = "criado_em")
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em")
    private OffsetDateTime atualizadoEm;

    @Column(name = "canal_venda", length = 50)
    private String canalVenda;

    @Column(name = "ultima_ocorrencia_tipo", length = 50)
    private String ultimaOcorrenciaTipo;

    @Column(name = "ultima_ocorrencia_descricao", length = 500)
    private String ultimaOcorrenciaDescricao;

    @Column(name = "ultima_ocorrencia_local", length = 200)
    private String ultimaOcorrenciaLocal;

    @Column(name = "ultima_ocorrencia_ocorrido_em")
    private OffsetDateTime ultimaOcorrenciaOcorridoEm;

    @Column(name = "sincronizado_em")
    private OffsetDateTime sincronizadoEm;

    @OneToMany(mappedBy = "entrega", cascade = CascadeType.ALL, orphanRemoval = false)
    private List<Ocorrencia> ocorrencias = new ArrayList<>();

    // Construtor padrão
    public Entrega() {
    }

    public String getCodigoRastreio() {
        return codigoRastreio;
    }

    public void setCodigoRastreio(String codigoRastreio) {
        this.codigoRastreio = codigoRastreio;
    }

    public String getNotaFiscal() {
        return notaFiscal;
    }

    public void setNotaFiscal(String notaFiscal) {
        this.notaFiscal = notaFiscal;
    }

    public String getPedidoCliente() {
        return pedidoCliente;
    }

    public void setPedidoCliente(String pedidoCliente) {
        this.pedidoCliente = pedidoCliente;
    }

    public String getDestinatarioNome() {
        return destinatarioNome;
    }

    public void setDestinatarioNome(String destinatarioNome) {
        this.destinatarioNome = destinatarioNome;
    }

    public String getDestinatarioCidade() {
        return destinatarioCidade;
    }

    public void setDestinatarioCidade(String destinatarioCidade) {
        this.destinatarioCidade = destinatarioCidade;
    }

    public String getDestinatarioUf() {
        return destinatarioUf;
    }

    public void setDestinatarioUf(String destinatarioUf) {
        this.destinatarioUf = destinatarioUf;
    }

    public String getOrigemCidade() {
        return origemCidade;
    }

    public void setOrigemCidade(String origemCidade) {
        this.origemCidade = origemCidade;
    }

    public String getOrigemUf() {
        return origemUf;
    }

    public void setOrigemUf(String origemUf) {
        this.origemUf = origemUf;
    }

    public BigDecimal getPesoKg() {
        return pesoKg;
    }

    public void setPesoKg(BigDecimal pesoKg) {
        this.pesoKg = pesoKg;
    }

    public Integer getVolumes() {
        return volumes;
    }

    public void setVolumes(Integer volumes) {
        this.volumes = volumes;
    }

    public BigDecimal getValorMercadoria() {
        return valorMercadoria;
    }

    public void setValorMercadoria(BigDecimal valorMercadoria) {
        this.valorMercadoria = valorMercadoria;
    }

    public BigDecimal getValorFrete() {
        return valorFrete;
    }

    public void setValorFrete(BigDecimal valorFrete) {
        this.valorFrete = valorFrete;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDate getPrevisaoEntrega() {
        return previsaoEntrega;
    }

    public void setPrevisaoEntrega(LocalDate previsaoEntrega) {
        this.previsaoEntrega = previsaoEntrega;
    }

    public OffsetDateTime getEntregueEm() {
        return entregueEm;
    }

    public void setEntregueEm(OffsetDateTime entregueEm) {
        this.entregueEm = entregueEm;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(OffsetDateTime criadoEm) {
        this.criadoEm = criadoEm;
    }

    public OffsetDateTime getAtualizadoEm() {
        return atualizadoEm;
    }

    public void setAtualizadoEm(OffsetDateTime atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }

    public String getCanalVenda() {
        return canalVenda;
    }

    public void setCanalVenda(String canalVenda) {
        this.canalVenda = canalVenda;
    }

    public String getUltimaOcorrenciaTipo() {
        return ultimaOcorrenciaTipo;
    }

    public void setUltimaOcorrenciaTipo(String ultimaOcorrenciaTipo) {
        this.ultimaOcorrenciaTipo = ultimaOcorrenciaTipo;
    }

    public String getUltimaOcorrenciaDescricao() {
        return ultimaOcorrenciaDescricao;
    }

    public void setUltimaOcorrenciaDescricao(String ultimaOcorrenciaDescricao) {
        this.ultimaOcorrenciaDescricao = ultimaOcorrenciaDescricao;
    }

    public String getUltimaOcorrenciaLocal() {
        return ultimaOcorrenciaLocal;
    }

    public void setUltimaOcorrenciaLocal(String ultimaOcorrenciaLocal) {
        this.ultimaOcorrenciaLocal = ultimaOcorrenciaLocal;
    }

    public OffsetDateTime getUltimaOcorrenciaOcorridoEm() {
        return ultimaOcorrenciaOcorridoEm;
    }

    public void setUltimaOcorrenciaOcorridoEm(OffsetDateTime ultimaOcorrenciaOcorridoEm) {
        this.ultimaOcorrenciaOcorridoEm = ultimaOcorrenciaOcorridoEm;
    }

    public OffsetDateTime getSincronizadoEm() {
        return sincronizadoEm;
    }

    public void setSincronizadoEm(OffsetDateTime sincronizadoEm) {
        this.sincronizadoEm = sincronizadoEm;
    }

    /**
     * Retorna a data de atualização formatada no fuso horário de Brasília (America/Sao_Paulo).
     * Usado pelos templates Thymeleaf para exibir sempre o horário local do Brasil.
     */
    public String getAtualizadoEmBrasilia() {
        if (atualizadoEm == null) return null;
        return atualizadoEm.atZoneSameInstant(java.time.ZoneId.of("America/Sao_Paulo"))
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", new java.util.Locale("pt", "BR")));
    }

    /**
     * Retorna a data de criação formatada no fuso horário de Brasília (America/Sao_Paulo).
     */
    public String getCriadoEmBrasilia() {
        if (criadoEm == null) return null;
        return criadoEm.atZoneSameInstant(java.time.ZoneId.of("America/Sao_Paulo"))
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", new java.util.Locale("pt", "BR")));
    }

    /**
     * Retorna a data de entrega formatada no fuso horário de Brasília.
     */
    public String getEntregueEmBrasilia() {
        if (entregueEm == null) return null;
        return entregueEm.atZoneSameInstant(java.time.ZoneId.of("America/Sao_Paulo"))
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", new java.util.Locale("pt", "BR")));
    }

    public List<Ocorrencia> getOcorrencias() {
        return ocorrencias;
    }

    public void setOcorrencias(List<Ocorrencia> ocorrencias) {
        this.ocorrencias = ocorrencias;
    }
}
