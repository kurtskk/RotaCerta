package com.rotacerta.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.Formatter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Configuração do ObjectMapper para integração com o portal RotaCerta.
 *
 * O portal retorna campos em snake_case (ex: codigo_rastreio, nota_fiscal).
 * Configuramos:
 * - PropertyNamingStrategy.SNAKE_CASE: mapeia campos snake_case do JSON para campos Java
 * - FAIL_ON_UNKNOWN_PROPERTIES = false: tolera campos adicionais no futuro
 * - WRITE_DATES_AS_TIMESTAMPS = false: datas em ISO-8601
 * - JavaTimeModule: suporte a tipos java.time (LocalDate, LocalDateTime)
 */
@Configuration
public class JacksonConfig implements WebMvcConfigurer {

    private static final ZoneId ZONE_BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter FORMATTER_BRASILIA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", new Locale("pt", "BR"));

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
        mapper.configure(SerializationFeature.WRITE_DATES_WITH_ZONE_ID, true);
        mapper.registerModule(new JavaTimeModule());
        mapper.setTimeZone(java.util.TimeZone.getTimeZone(ZONE_BRASILIA));
        return mapper;
    }

    /**
     * Registra um Formatter para OffsetDateTime que converte instantaneamente
     * para o fuso de Brasília antes de formatar, garantindo que as datas
     * sejam exibidas sempre no horário local (America/Sao_Paulo) tanto na
     * serialização JSON quanto nos templates Thymeleaf.
     */
    @Bean
    public Formatter<OffsetDateTime> offsetDateTimeFormatter() {
        return new Formatter<OffsetDateTime>() {
            @Override
            public String print(OffsetDateTime object, Locale locale) {
                if (object == null) return "";
                return object.atZoneSameInstant(ZONE_BRASILIA).format(FORMATTER_BRASILIA);
            }

            @Override
            public OffsetDateTime parse(String text, Locale locale) {
                return OffsetDateTime.parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            }
        };
    }
}
