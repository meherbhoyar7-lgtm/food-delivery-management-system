package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Standardized pagination wrapper for list, search, and filter responses.
 *
 * @param <T> item DTO type
 */
@Schema(description = "Paginated API response wrapper")
public record PagedResponse<T>(
        @Schema(description = "Current page items")
        List<T> content,
        @Schema(description = "Zero-based page index", example = "0")
        int page,
        @Schema(description = "Page size", example = "10")
        int size,
        @Schema(description = "Total matching elements", example = "1")
        long totalElements,
        @Schema(description = "Total available pages", example = "1")
        int totalPages,
        @Schema(description = "Whether this is the last page", example = "true")
        boolean last
) {

    public static <T> PagedResponse<T> from(Page<T> pageData) {
        return new PagedResponse<>(
                pageData.getContent(),
                pageData.getNumber(),
                pageData.getSize(),
                pageData.getTotalElements(),
                pageData.getTotalPages(),
                pageData.isLast()
        );
    }
}
