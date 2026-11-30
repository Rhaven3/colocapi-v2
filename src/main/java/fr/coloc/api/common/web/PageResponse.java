package fr.coloc.api.common.web;

import java.util.List;

/**
 * Page de résultats.
 *
 * @param content éléments de la page
 * @param page    métadonnées de pagination
 */
public record PageResponse<T>(List<T> content, PageMetadata page) {

    public record PageMetadata(int number, int size, long totalElements, int totalPages) {
    }

    /** Découpe une liste complète déjà triée. */
    public static <T> PageResponse<T> of(List<T> all, int number, int size) {
        int from = (int) Math.min((long) number * size, all.size());
        int to = Math.min(from + size, all.size());
        int totalPages = (all.size() + size - 1) / size;
        return new PageResponse<>(all.subList(from, to), new PageMetadata(number, size, all.size(), totalPages));
    }
}
