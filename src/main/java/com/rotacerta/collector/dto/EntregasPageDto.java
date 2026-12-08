package com.rotacerta.collector.dto;

import java.util.List;

/**
 * DTO de resposta paginada da listagem de entregas.
 */
public class EntregasPageDto {

    private List<EntregaDto> itens;
    private Integer pagina;
    private Integer por_pagina;
    private Long total;
    private Integer total_paginas;

    public List<EntregaDto> getItens() { return itens; }
    public void setItens(List<EntregaDto> itens) { this.itens = itens; }
    public Integer getPagina() { return pagina; }
    public void setPagina(Integer pagina) { this.pagina = pagina; }
    public Integer getPor_pagina() { return por_pagina; }
    public void setPor_pagina(Integer por_pagina) { this.por_pagina = por_pagina; }
    public Long getTotal() { return total; }
    public void setTotal(Long total) { this.total = total; }
    public Integer getTotal_paginas() { return total_paginas; }
    public void setTotal_paginas(Integer total_paginas) { this.total_paginas = total_paginas; }
}
