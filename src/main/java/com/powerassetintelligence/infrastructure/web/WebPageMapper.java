package com.powerassetintelligence.infrastructure.web;

import com.powerassetintelligence.application.exception.InvalidPageRequestException;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class WebPageMapper {
    private WebPageMapper() {}

    public static PageRequest toPageRequest(Pageable pageable, Set<String> allowedSortFields) {
        if (pageable == null) {
            return PageRequest.of(PageRequest.DEFAULT_PAGE, PageRequest.DEFAULT_SIZE, List.of());
        }
        if (allowedSortFields == null) {
            throw new IllegalArgumentException("allowedSortFields must not be null");
        }
        var sortOrders = pageable.getSort().stream()
                .map(order -> {
                    String field = order.getProperty();
                    if (field == null || !allowedSortFields.contains(field)) {
                        throw new InvalidPageRequestException(
                                "Unsupported sort field: " + field);
                    }
                    return new PageRequest.SortOrder(
                            field,
                            order.getDirection() == Sort.Direction.ASC
                                    ? PageRequest.SortOrder.Direction.ASC
                                    : PageRequest.SortOrder.Direction.DESC
                    );
                })
                .toList();
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sortOrders);
    }

    public static <T> PageResult<T> toPageResult(Page<T> page) {
        var content = page.getContent().stream().toList();
        return new PageResult<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    public static <T> PageResult<T> mapPage(Page<T> page, java.util.function.Function<T, T> mapper) {
        var content = page.getContent().stream().map(mapper).toList();
        return new PageResult<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
