package com.ingesoft.shop.service.support;

import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/**
 * Fabrica unica de {@link Pageable} para el catalogo publico y la gestion
 * admin de productos.
 */
@Component
public class PageableFactory {

    public static final Set<String> SORTABLE = Set.of("name", "price", "stock", "createdAt", "updatedAt");

    private static final int MAX_PAGE_SIZE = 100;

    public Pageable of(int page, int size, String sort, String defaultSort) {
        String fallback = SORTABLE.contains(defaultSort) ? defaultSort : "name";
        String normalizedSort = (sort == null || sort.isBlank()) ? fallback : sort.trim();

        Sort.Direction direction = Sort.Direction.ASC;
        String[] parts = normalizedSort.split(",", 2);
        String property = parts[0].trim();
        if (parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())) {
            direction = Sort.Direction.DESC;
        }
        if (property.startsWith("-")) {
            direction = Sort.Direction.DESC;
            property = property.substring(1);
        }
        property = property.trim().toLowerCase(Locale.ROOT);
        if (!SORTABLE.contains(property)) {
            property = fallback;
        }

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageRequest.of(safePage, safeSize, Sort.by(direction, property));
    }
}
