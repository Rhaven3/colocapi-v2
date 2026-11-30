package fr.coloc.api.common.web;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * Page de résultats.
 *
 * @param content éléments de la page
 * @param page    métadonnées de pagination
 */
public record PageResponse<T>(List<T> content, PageMetadata page) {

    public record PageMetadata(int number, int size, long totalElements, int totalPages) {}

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                new PageMetadata(page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages()));
    }
}
