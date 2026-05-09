package com.jupjup.item.service;

import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.item.domain.Item;
import com.jupjup.item.repository.ItemRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * 온비드 물건 썸네일 프록시 서비스.
 *
 * <p>온비드 측 응답이 {@code Content-Type: application/octet-stream} +
 * {@code X-Content-Type-Options: nosniff} + {@code Content-Disposition: attachment}
 * 조합으로 내려와서 브라우저가 {@code <img>} 태그에서 직접 그리지 못한다.
 * 이 서비스는 onbid 응답을 받아 매직 바이트로 image/png 또는 image/jpeg 로 재포장한다.</p>
 */
@Slf4j
@Service
public class ItemThumbnailService {

    private final ItemRepository itemRepository;
    private final WebClient      onbidImageWebClient;

    public ItemThumbnailService(
            ItemRepository itemRepository,
            @Qualifier("onbidImageWebClient") WebClient onbidImageWebClient
    ) {
        this.itemRepository      = itemRepository;
        this.onbidImageWebClient = onbidImageWebClient;
    }

    public record Thumbnail(byte[] bytes, MediaType contentType) {}

    /** thngNo 의 첫 사진(idx=0). 썸네일 alias. */
    public Optional<Thumbnail> fetchFirstPhoto(String thngNo) {
        return fetchPhoto(thngNo, 0);
    }

    /** thngNo 의 idx 번째 사진을 받아 image/* 로 변환해 반환. 범위 밖이면 empty. */
    public Optional<Thumbnail> fetchPhoto(String thngNo, int idx) {
        String absoluteUrl = itemRepository.findByThngNo(thngNo)
                .flatMap(item -> photoUrlAt(item, idx))
                .orElse(null);
        if (absoluteUrl == null) return Optional.empty();

        try {
            byte[] body = onbidImageWebClient.get()
                    .uri(absoluteUrl)
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .block(Duration.ofSeconds(10));

            if (body == null || body.length == 0) return Optional.empty();
            return Optional.of(new Thumbnail(body, sniffImageType(body)));

        } catch (WebClientResponseException e) {
            log.warn("사진 다운로드 실패: thngNo={}, idx={}, status={}", thngNo, idx, e.getStatusCode());
            return Optional.empty();
        } catch (Exception e) {
            log.warn("사진 다운로드 예외: thngNo={}, idx={}, msg={}", thngNo, idx, e.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<String> photoUrlAt(Item item, int idx) {
        OnbidItemDetailRaw raw = item.getDetailJson();
        if (raw == null) return Optional.empty();
        List<OnbidItemDetailRaw.PotoUrl> list = raw.getPotoUrlList();
        if (list == null || idx < 0 || idx >= list.size()) return Optional.empty();
        String url = list.get(idx).getUrlAdr();
        if (url == null || url.isBlank()) return Optional.empty();
        return Optional.of(url);
    }

    /** 매직 바이트로 PNG/JPEG 판별. 알 수 없으면 octet-stream(호출자가 404 처리). */
    private static MediaType sniffImageType(byte[] b) {
        if (b.length >= 4
                && (b[0] & 0xFF) == 0x89
                && (b[1] & 0xFF) == 0x50
                && (b[2] & 0xFF) == 0x4E
                && (b[3] & 0xFF) == 0x47) {
            return MediaType.IMAGE_PNG;
        }
        if (b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF) {
            return MediaType.IMAGE_JPEG;
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
