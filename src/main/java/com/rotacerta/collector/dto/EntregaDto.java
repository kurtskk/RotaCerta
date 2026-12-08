package com.rotacerta.collector.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * DTO de resposta do endpoint de listagem e detalhes de entregas do portal.
 * Reflete exatamente a estrutura JSON observada no tráfego real.
 */
public class EntregaDto {

    @NotBlank(message = "código de rastreio é obrigatório")
    private String codigo_rastreio;
    private String nota_fiscal;
    private String pedido_cliente;
    private Destinatario destinatario;
    private Origem origem;
    @NotNull(message = "peso é obrigatório")
    @PositiveOrZero(message = "peso não pode ser negativo")
    private BigDecimal peso_kg;
    @PositiveOrZero(message = "volumes não pode ser negativo")
    private Integer volumes;
    private BigDecimal valor_mercadoria;
    private BigDecimal valor_frete;
    @NotBlank(message = "status é obrigatório")
    private String status;
    private LocalDate previsao_entrega;
    private OffsetDateTime entregue_em;
    private OffsetDateTime criado_em;
    private OffsetDateTime atualizado_em;
    private String canal_venda;
    private UltimaOcorrencia ultima_ocorrencia;
    private List<OcorrenciaDto> ocorrencias;

    public String getCodigo_rastreio() { return codigo_rastreio; }
    public void setCodigo_rastreio(String codigo_rastreio) { this.codigo_rastreio = codigo_rastreio; }

    public String getNota_fiscal() { return nota_fiscal; }
    public void setNota_fiscal(String nota_fiscal) { this.nota_fiscal = nota_fiscal; }

    public String getPedido_cliente() { return pedido_cliente; }
    public void setPedido_cliente(String pedido_cliente) { this.pedido_cliente = pedido_cliente; }

    public Destinatario getDestinatario() { return destinatario; }
    public void setDestinatario(Destinatario destinatario) { this.destinatario = destinatario; }

    public Origem getOrigem() { return origem; }
    public void setOrigem(Origem origem) { this.origem = origem; }

    public BigDecimal getPeso_kg() { return peso_kg; }
    public void setPeso_kg(BigDecimal peso_kg) { this.peso_kg = peso_kg; }

    public Integer getVolumes() { return volumes; }
    public void setVolumes(Integer volumes) { this.volumes = volumes; }

    public BigDecimal getValor_mercadoria() { return valor_mercadoria; }
    public void setValor_mercadoria(BigDecimal valor_mercadoria) { this.valor_mercadoria = valor_mercadoria; }

    public BigDecimal getValor_frete() { return valor_frete; }
    public void setValor_frete(BigDecimal valor_frete) { this.valor_frete = valor_frete; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDate getPrevisao_entrega() { return previsao_entrega; }
    public void setPrevisao_entrega(LocalDate previsao_entrega) { this.previsao_entrega = previsao_entrega; }

    public OffsetDateTime getEntregue_em() { return entregue_em; }
    public void setEntregue_em(OffsetDateTime entregue_em) { this.entregue_em = entregue_em; }

    public OffsetDateTime getCriado_em() { return criado_em; }
    public void setCriado_em(OffsetDateTime criado_em) { this.criado_em = criado_em; }

    public OffsetDateTime getAtualizado_em() { return atualizado_em; }
    public void setAtualizado_em(OffsetDateTime atualizado_em) { this.atualizado_em = atualizado_em; }

    public String getCanal_venda() { return canal_venda; }
    public void setCanal_venda(String canal_venda) { this.canal_venda = canal_venda; }

    public UltimaOcorrencia getUltima_ocorrencia() { return ultima_ocorrencia; }
    public void setUltima_ocorrencia(UltimaOcorrencia ultima_ocorrencia) { this.ultima_ocorrencia = ultima_ocorrencia; }

    public List<OcorrenciaDto> getOcorrencias() { return ocorrencias; }
    public void setOcorrencias(List<OcorrenciaDto> ocorrencias) { this.ocorrencias = ocorrencias; }

    public static class Destinatario {
        private String nome;
        private String cidade;
        private String uf;
        public String getNome() { return nome; }
        public void setNome(String nome) { this.nome = nome; }
        public String getCidade() { return cidade; }
        public void setCidade(String cidade) { this.cidade = cidade; }
        public String getUf() { return uf; }
        public void setUf(String uf) { this.uf = uf; }
    }

    public static class Origem {
        private String cidade;
        private String uf;
        public String getCidade() { return cidade; }
        public void setCidade(String cidade) { this.cidade = cidade; }
        public String getUf() { return uf; }
        public void setUf(String uf) { this.uf = uf; }
    }

    public static class UltimaOcorrencia {
        private String tipo;
        private String descricao;
        private String local;
        @JsonProperty("ocorrido_em")
        private OffsetDateTime ocorrido_em;
        public String getTipo() { return tipo; }
        public void setTipo(String tipo) { this.tipo = tipo; }
        public String getDescricao() { return descricao; }
        public void setDescricao(String descricao) { this.descricao = descricao; }
        public String getLocal() { return local; }
        public void setLocal(String local) { this.local = local; }
        public OffsetDateTime getOcorrido_em() { return ocorrido_em; }
        public void setOcorrido_em(OffsetDateTime ocorrido_em) { this.ocorrido_em = ocorrido_em; }
    }

    public static class OcorrenciaDto {
        private String tipo;
        private String descricao;
        private String local;
        @JsonProperty("ocorrido_em")
        private OffsetDateTime ocorrido_em;
        public String getTipo() { return tipo; }
        public void setTipo(String tipo) { this.tipo = tipo; }
        public String getDescricao() { return descricao; }
        public void setDescricao(String descricao) { this.descricao = descricao; }
        public String getLocal() { return local; }
        public void setLocal(String local) { this.local = local; }
        public OffsetDateTime getOcorrido_em() { return ocorrido_em; }
        public void setOcorrido_em(OffsetDateTime ocorrido_em) { this.ocorrido_em = ocorrido_em; }
    }
}
