package com.fooddelivery.util;

import com.fooddelivery.exception.InvalidRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Validates and constructs bounded {@link Pageable} requests.
 */
public final class PaginationValidator {

    public static final int MAX_PAGE_SIZE = 50;

    private PaginationValidator() {
    }

    public static Pageable toPageable(int page, int size, Sort sort) {
        if (page < 0) {
            throw new InvalidRequestException("Page index must not be negative.");
        }
        if (size <= 0 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        return PageRequest.of(page, size, sort);
    }
}
