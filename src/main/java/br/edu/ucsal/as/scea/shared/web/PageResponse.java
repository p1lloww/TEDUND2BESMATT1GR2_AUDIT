package br.edu.ucsal.as.scea.shared.web;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * One page of a listing (RF020, EST-05). Own envelope instead of Spring's {@code Page}, whose JSON
 * is not a stable contract.
 *
 * <p>Pages count from 0. The routes take {@code page} and {@code size}; the default and the
 * maximum size are the constants here, so every listing answers the same way.
 *
 * @param content items of this page
 * @param page number of this page, from 0
 * @param size page size asked for (the page may hold fewer items)
 * @param totalElements items in all pages
 * @param totalPages number of pages for this size
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    /** Default of the {@code page} parameter; a constant text because annotations need one. */
    public static final String FIRST_PAGE = "0";

    /** Default of the {@code size} parameter. */
    public static final String DEFAULT_SIZE = "20";

    /** Largest {@code size} accepted: bigger values answer 400 instead of loading everything. */
    public static final int MAX_SIZE = 100;

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(), page.getNumber(),
                page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
