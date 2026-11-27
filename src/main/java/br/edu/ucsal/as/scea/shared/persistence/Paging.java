package br.edu.ucsal.as.scea.shared.persistence;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Page request of the listings (RF020). The order is always set here, never by the client, so a
 * request cannot sort by an internal field. The id breaks ties: without it, equal names could
 * repeat or skip an item between two pages.
 */
public final class Paging {

    private Paging() {
    }

    public static Pageable of(int page, int size, String sortBy) {
        return PageRequest.of(page, size, Sort.by(sortBy).ascending().and(Sort.by("id").ascending()));
    }
}
