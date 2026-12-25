package com.powerassetintelligence.application.port.out;

import com.powerassetintelligence.application.exception.InvalidPageRequestException;
import java.util.List;

public record PageRequest(int page, int size, List<SortOrder> sort) {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 200;

    public PageRequest {
        sort = List.copyOf(sort == null ? List.of() : sort);
    }

    public static PageRequest of(int page, int size, List<SortOrder> sort) {
        if (page < 0) {
            throw new InvalidPageRequestException("Page index must not be negative");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidPageRequestException(
                    "Page size must be between 1 and " + MAX_SIZE);
        }
        List<SortOrder> normalizedSort = sort == null ? List.of() : sort;
        for (SortOrder order : normalizedSort) {
            if (order == null || order.field() == null || order.field().isBlank()) {
                throw new InvalidPageRequestException("Sort field must not be blank");
            }
            if (order.direction() == null) {
                throw new InvalidPageRequestException(
                        "Sort direction is required for field: " + order.field());
            }
        }
        return new PageRequest(page, size, normalizedSort);
    }

    public record SortOrder(String field, Direction direction) {
        public enum Direction { ASC, DESC }
    }
}
