package com.jupjup.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 온비드 관련 WebClient 빈 설정.
 *
 * <ul>
 *   <li>{@code onbidWebClient}      — 공공데이터포털 차세대 API (JSON)</li>
 *   <li>{@code onbidImageWebClient} — onbid.co.kr 의 물건 사진 다운로드 (binary).
 *       응답 Content-Type 이 octet-stream 으로 와서 브라우저가 직접 못 그림 →
 *       백엔드가 image/* 로 재포장하기 위한 호출용</li>
 * </ul>
 */
@Configuration
public class WebClientConfig {

    @Value("${onbid.api.base-url}")
    private String onbidBaseUrl;

    @Bean(name = "onbidWebClient")
    public WebClient onbidWebClient() {
        HttpClient httpClient = HttpClient.create()
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5_000)
            .responseTimeout(Duration.ofSeconds(10))
            .doOnConnected(conn -> conn
                .addHandlerLast(new ReadTimeoutHandler(10, TimeUnit.SECONDS))
                .addHandlerLast(new WriteTimeoutHandler(5, TimeUnit.SECONDS))
            );

        return WebClient.builder()
            .baseUrl(onbidBaseUrl)
            .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .clientConnector(new ReactorClientHttpConnector(httpClient))
            .build();
    }

    @Bean(name = "onbidImageWebClient")
    public WebClient onbidImageWebClient() {
        HttpClient httpClient = HttpClient.create()
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 3_000)
            .responseTimeout(Duration.ofSeconds(8))
            .doOnConnected(conn -> conn
                .addHandlerLast(new ReadTimeoutHandler(8, TimeUnit.SECONDS))
                .addHandlerLast(new WriteTimeoutHandler(5, TimeUnit.SECONDS))
            );

        // 이미지 응답은 보통 50~200KB. 1MB 상한이면 충분.
        return WebClient.builder()
            .baseUrl("https://www.onbid.co.kr")
            .codecs(c -> c.defaultCodecs().maxInMemorySize(1024 * 1024))
            .clientConnector(new ReactorClientHttpConnector(httpClient))
            .build();
    }
}
