package com.rotacerta.collector;

import com.rotacerta.collector.dto.EntregaDto;
import com.rotacerta.persistence.entity.Entrega;
import com.rotacerta.persistence.repository.EntregaRepository;
import com.rotacerta.persistence.repository.OcorrenciaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class EntregaServiceTest {

    @Mock
    private PortalClient portalClient;

    @Mock
    private EntregaRepository entregaRepository;

    @Mock
    private OcorrenciaRepository ocorrenciaRepository;

    @InjectMocks
    private EntregaService entregaService;

    private EntregaDto dto;

    @BeforeEach
    void setUp() {
        dto = new EntregaDto();
        dto.setCodigo_rastreio("RC123456789BR");
        dto.setNota_fiscal("1001");
        dto.setPedido_cliente("PD-2024-001");
        dto.setStatus("em_rota_entrega");
        dto.setPeso_kg(new BigDecimal("2.500"));
        dto.setVolumes(1);
        dto.setValor_mercadoria(new BigDecimal("450.00"));
        dto.setValor_frete(new BigDecimal("25.00"));
        dto.setCriado_em(OffsetDateTime.parse("2024-12-01T08:30:00-03:00"));
        dto.setAtualizado_em(OffsetDateTime.parse("2024-12-07T14:20:00-03:00"));

        EntregaDto.Destinatario dest = new EntregaDto.Destinatario();
        dest.setNome("Maria Silva");
        dest.setCidade("São Paulo");
        dest.setUf("SP");
        dto.setDestinatario(dest);

        EntregaDto.Origem orig = new EntregaDto.Origem();
        orig.setCidade("Campinas");
        orig.setUf("SP");
        dto.setOrigem(orig);
    }

    @Test
    void mapearDtoParaEntidade_deveCopiarTodosOsCampos() {
        Entrega entrega = entregaService.mapearDtoParaEntidade(dto);

        assertEquals("RC123456789BR", entrega.getCodigoRastreio());
        assertEquals("1001", entrega.getNotaFiscal());
        assertEquals("PD-2024-001", entrega.getPedidoCliente());
        assertEquals("Maria Silva", entrega.getDestinatarioNome());
        assertEquals("São Paulo", entrega.getDestinatarioCidade());
        assertEquals("SP", entrega.getDestinatarioUf());
        assertEquals("Campinas", entrega.getOrigemCidade());
        assertEquals("SP", entrega.getOrigemUf());
        assertEquals(new BigDecimal("2.500"), entrega.getPesoKg());
        assertEquals(Integer.valueOf(1), entrega.getVolumes());
        assertEquals(new BigDecimal("450.00"), entrega.getValorMercadoria());
        assertEquals(new BigDecimal("25.00"), entrega.getValorFrete());
        assertEquals("em_rota_entrega", entrega.getStatus());
    }

    @Test
    void mapearDtoParaEntidade_deveTratarDestinatarioNulo() {
        dto.setDestinatario(null);
        Entrega entrega = entregaService.mapearDtoParaEntidade(dto);

        assertNull(entrega.getDestinatarioNome());
        assertNull(entrega.getDestinatarioCidade());
        assertNull(entrega.getDestinatarioUf());
        assertEquals("RC123456789BR", entrega.getCodigoRastreio());
    }

    @Test
    void mapearDtoParaEntidade_deveTratarOrigemNulo() {
        dto.setOrigem(null);
        Entrega entrega = entregaService.mapearDtoParaEntidade(dto);

        assertNull(entrega.getOrigemCidade());
        assertNull(entrega.getOrigemUf());
        assertEquals("RC123456789BR", entrega.getCodigoRastreio());
    }
}
