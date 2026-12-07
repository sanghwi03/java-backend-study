package io.github.sanghwi03.itemexchange.global.common;

import java.util.List;
import org.springframework.data.domain.Page;

/** 페이지 응답 공통 형식. (스프링 Page 객체를 그대로 내보내지 않고 필요한 값만 노출) */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext()
        );
    }
}
