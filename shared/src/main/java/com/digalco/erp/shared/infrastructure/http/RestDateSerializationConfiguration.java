package com.digalco.erp.shared.infrastructure.http;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.ext.javatime.deser.LocalDateDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.module.SimpleModule;

// The single REST date contract of the bridge (ADR-061): the canonical interchange format of
// the Spanish market, a LocalDate always travels as dd-MM-yyyy and a LocalDateTime always as
// dd-MM-yyyy HH:mm:ss, whatever the module that owns the DTO is. The sub-second part is
// deliberately truncated: the ERP columns that back these timestamps carry no fraction either.
// The domain value objects keep the very same ERP-side format; this policy governs the wire.
@Configuration
public class RestDateSerializationConfiguration {

    private static final DateTimeFormatter LOCAL_DATE_PATTERN =
            DateTimeFormatter.ofPattern("dd-MM-uuuu")
                    .withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter LOCAL_DATE_TIME_PATTERN =
            DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm:ss")
                    .withResolverStyle(ResolverStyle.STRICT);

    @Bean
    public JsonMapperBuilderCustomizer restDateSerializationCustomizer() {
        return builder -> {
            SimpleModule module = new SimpleModule("rest-date-serialization");
            module.addSerializer(LocalDate.class, new LocalDateSerializer(LOCAL_DATE_PATTERN));
            module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(LOCAL_DATE_TIME_PATTERN));
            module.addDeserializer(LocalDate.class, new LocalDateDeserializer(LOCAL_DATE_PATTERN));
            module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(LOCAL_DATE_TIME_PATTERN));
            builder.addModule(module);
            builder.disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS);
        };
    }
}
