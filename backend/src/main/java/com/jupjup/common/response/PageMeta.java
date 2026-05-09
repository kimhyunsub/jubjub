package com.jupjup.common.response;

/**
 * 페이지네이션 메타 정보.
 * 모든 목록 API 에서 공용으로 사용한다.
 */
public record PageMeta(
        int currentPage,
        int size,
        long totalCount,
        int totalPages,
        boolean hasNext,
        boolean hasPrev
) {

    public static PageMeta of(int currentPage, int size, long totalCount) {
        int totalPages = (int) Math.ceil((double) totalCount / size);
        // totalCount == 0 이면 totalPages = 0 처리
        if (totalPages == 0 && totalCount > 0) totalPages = 1;
        return new PageMeta(
                currentPage,
                size,
                totalCount,
                totalPages,
                currentPage < totalPages,
                currentPage > 1
        );
    }
}
