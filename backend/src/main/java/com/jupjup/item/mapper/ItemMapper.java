package com.jupjup.item.mapper;

import com.jupjup.infra.onbid.dto.OnbidItemDetailRaw;
import com.jupjup.item.domain.Item;
import com.jupjup.item.dto.ItemDetailResponse;
import com.jupjup.item.dto.ItemSummaryResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.Collections;
import java.util.List;

/**
 * Item 엔티티 ↔ DTO 변환.
 * MapStruct 가 Spring 빈으로 생성한다 (componentModel = "spring").
 */
@Mapper(componentModel = "spring")
public interface ItemMapper {

    /**
     * Item 엔티티를 목록용 DTO 로 변환.
     * thumbnailUrl 은 onbid 원본 URL 이 아니라 백엔드 프록시 path 를 내려준다 —
     * onbid 응답이 octet-stream + nosniff 라 브라우저가 직접 못 그리기 때문.
     * 사진이 아예 없으면 null.
     */
    @Mapping(target = "thumbnailUrl", source = ".", qualifiedByName = "thumbnailProxyPath")
    @Mapping(target = "status", expression = "java(item.getStatus().name())")
    @Mapping(target = "failCount", expression = "java(item.getFailCount() != null ? item.getFailCount() : 0)")
    ItemSummaryResponse toSummaryResponse(Item item);

    /**
     * Item 엔티티를 상세 응답 DTO 로 변환.
     * dataComplete = detailCollected (Boolean → boolean, null → false)
     * photos 는 onbid 원본 URL 이 아닌 백엔드 프록시 path 리스트.
     */
    @Mapping(target = "status", expression = "java(item.getStatus().name())")
    @Mapping(target = "failCount", expression = "java(item.getFailCount() != null ? item.getFailCount() : 0)")
    @Mapping(target = "photos", source = ".", qualifiedByName = "photoProxyPaths")
    @Mapping(target = "dataComplete", expression = "java(Boolean.TRUE.equals(item.getDetailCollected()))")
    ItemDetailResponse toDetailResponse(Item item);

    @Named("thumbnailProxyPath")
    default String thumbnailProxyPath(Item item) {
        OnbidItemDetailRaw raw = item.getDetailJson();
        if (raw == null || raw.getPotoUrlList() == null || raw.getPotoUrlList().isEmpty()) {
            return null;
        }
        String url = raw.getPotoUrlList().get(0).getUrlAdr();
        if (url == null || url.isBlank()) return null;
        return "/api/v1/items/" + item.getThngNo() + "/thumbnail";
    }

    @Named("photoProxyPaths")
    default List<String> photoProxyPaths(Item item) {
        OnbidItemDetailRaw raw = item.getDetailJson();
        if (raw == null || raw.getPotoUrlList() == null || raw.getPotoUrlList().isEmpty()) {
            return Collections.emptyList();
        }
        var photos = raw.getPotoUrlList();
        java.util.List<String> result = new java.util.ArrayList<>(photos.size());
        for (int i = 0; i < photos.size(); i++) {
            String url = photos.get(i).getUrlAdr();
            if (url != null && !url.isBlank()) {
                result.add("/api/v1/items/" + item.getThngNo() + "/photos/" + i);
            }
        }
        return result;
    }
}
