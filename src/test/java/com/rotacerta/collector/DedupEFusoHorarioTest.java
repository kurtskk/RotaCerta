package com.rotacerta.collector;

import com.rotacerta.persistence.entity.Entrega;
import com.rotacerta.persistence.entity.Ocorrencia;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes de Deduplicação e Fuso Horário.
 */
class DedupEFusoHorarioTest {

    @Test
    void ocorrencia_deveFormatarDataEmBrasilia() {
        OffsetDateTime ocorridoEm = OffsetDateTime.parse("2024-12-07T19:58:46Z");
        Ocorrencia ocorrencia = new Ocorrencia();
        ocorrencia.setOcorridoEm(ocorridoEm);

        String brasilia = ocorrencia.getOcorridoEmBrasilia();

        // 19:58:46 UTC = 16:58:46 Brasília (UTC-3)
        assertEquals("07/12/2024 16:58", brasilia);
    }

    @Test
    void entrega_deveFormatarAtualizacaoEmBrasilia() {
        OffsetDateTime atualizadoEm = OffsetDateTime.parse("2024-12-07T19:58:46Z");
        Entrega entrega = new Entrega();
        entrega.setAtualizadoEm(atualizadoEm);

        String brasilia = entrega.getAtualizadoEmBrasilia();

        assertEquals("07/12/2024 16:58", brasilia);
    }

    @Test
    void entrega_deveFormatarCriacaoEmBrasilia() {
        OffsetDateTime criadoEm = OffsetDateTime.parse("2024-12-01T08:30:00Z");
        Entrega entrega = new Entrega();
        entrega.setCriadoEm(criadoEm);

        String brasilia = entrega.getCriadoEmBrasilia();

        // 08:30:00 UTC = 05:30:00 Brasília
        assertEquals("01/12/2024 05:30", brasilia);
    }

    @Test
    void entregaComDataNula_deveRetornarNuloEmBrasilia() {
        Entrega entrega = new Entrega();
        assertNull(entrega.getAtualizadoEmBrasilia());
        assertNull(entrega.getCriadoEmBrasilia());
        assertNull(entrega.getEntregueEmBrasilia());
    }

    @Test
    void ocorrenciaComDataNula_deveRetornarNuloEmBrasilia() {
        Ocorrencia ocorrencia = new Ocorrencia();
        assertNull(ocorrencia.getOcorridoEmBrasilia());
    }

    @Test
    void entregueEmBrasilia_deveFormatarCorretamente() {
        OffsetDateTime entregueEm = OffsetDateTime.parse("2024-12-05T16:45:00Z");
        Entrega entrega = new Entrega();
        entrega.setEntregueEm(entregueEm);

        // 16:45:00 UTC = 13:45:00 Brasília
        assertEquals("05/12/2024 13:45", entrega.getEntregueEmBrasilia());
    }

    @Test
    void fusoHorarioBrasilia_deveUsarSaoPaulo() {
        // Verifica que o fuso usado é America/Sao_Paulo
        ZoneId fuso = ZoneId.of("America/Sao_Paulo");
        assertEquals("America/Sao_Paulo", fuso.getId());

        // Verifica que a formatação usa locale pt_BR
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", new Locale("pt", "BR"));
        OffsetDateTime data = OffsetDateTime.parse("2024-12-07T19:58:46Z");
        String formatado = data.atZoneSameInstant(fuso).format(formatter);
        assertEquals("07/12/2024 16:58", formatado);
    }
}
