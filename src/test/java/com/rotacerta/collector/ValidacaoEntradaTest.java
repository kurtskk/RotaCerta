package com.rotacerta.collector.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes de Validação de Entrada (DTOs).
 *
 * Garante que campos obrigatórios sejam validados
 * e valores inválidos sejam rejeitados antes de processar.
 */
class ValidacaoEntradaTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void entregaDtoSemCodigoRastreio_deveGerarViolacao() {
        EntregaDto dto = new EntregaDto();
        dto.setStatus("entregue");
        dto.setPeso_kg(BigDecimal.valueOf(1.0));
        dto.setVolumes(1);

        Set<ConstraintViolation<EntregaDto>> violacoes = validator.validate(dto);
        assertFalse(violacoes.isEmpty());
        assertTrue(violacoes.stream().anyMatch(v ->
                v.getPropertyPath().toString().equals("codigo_rastreio")));
    }

    @Test
    void entregaDtoSemStatus_deveGerarViolacao() {
        EntregaDto dto = new EntregaDto();
        dto.setCodigo_rastreio("RC123456789BR");
        dto.setPeso_kg(BigDecimal.valueOf(1.0));

        Set<ConstraintViolation<EntregaDto>> violacoes = validator.validate(dto);
        assertFalse(violacoes.isEmpty());
        assertTrue(violacoes.stream().anyMatch(v ->
                v.getPropertyPath().toString().equals("status")));
    }

    @Test
    void entregaDtoComPesoNegativo_deveGerarViolacao() {
        EntregaDto dto = new EntregaDto();
        dto.setCodigo_rastreio("RC123456789BR");
        dto.setStatus("entregue");
        dto.setPeso_kg(BigDecimal.valueOf(-1.0));

        Set<ConstraintViolation<EntregaDto>> violacoes = validator.validate(dto);
        assertFalse(violacoes.isEmpty());
        assertTrue(violacoes.stream().anyMatch(v ->
                v.getPropertyPath().toString().equals("peso_kg")));
    }

    @Test
    void entregaDtoValido_deveSemViolacoes() {
        EntregaDto dto = new EntregaDto();
        dto.setCodigo_rastreio("RC123456789BR");
        dto.setNota_fiscal("1001");
        dto.setStatus("entregue");
        dto.setPeso_kg(BigDecimal.valueOf(2.500));
        dto.setVolumes(1);
        dto.setCriado_em(OffsetDateTime.now());
        dto.setAtualizado_em(OffsetDateTime.now());

        Set<ConstraintViolation<EntregaDto>> violacoes = validator.validate(dto);
        assertTrue(violacoes.isEmpty());
    }

    @Test
    void entregaDtoComVolumesNegativo_deveGerarViolacao() {
        EntregaDto dto = new EntregaDto();
        dto.setCodigo_rastreio("RC123456789BR");
        dto.setStatus("entregue");
        dto.setPeso_kg(BigDecimal.valueOf(1.0));
        dto.setVolumes(-1);

        Set<ConstraintViolation<EntregaDto>> violacoes = validator.validate(dto);
        assertFalse(violacoes.isEmpty());
        assertTrue(violacoes.stream().anyMatch(v ->
                v.getPropertyPath().toString().equals("volumes")));
    }
}
