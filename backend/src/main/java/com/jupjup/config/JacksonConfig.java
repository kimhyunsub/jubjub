package com.jupjup.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Jackson ObjectMapper 전역 설정.
 *
 * <p>온비드 API 특성:
 * 목록 응답에서 1건이면 Object, 2건 이상이면 Array 로 내려온다.
 * {@code ACCEPT_SINGLE_VALUE_AS_ARRAY} 로 역직렬화를 통일한다.</p>
 */
@Configuration
public class JacksonConfig {

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                // Instant 를 숫자 타임스탬프가 아닌 ISO-8601 문자열로 직렬화
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                // 온비드: 목록 1건 → Object (배열 아님) 대응
                .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
                // 알 수 없는 JSON 필드 무시 (온비드 응답 스키마 변경에 대응)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }
}
