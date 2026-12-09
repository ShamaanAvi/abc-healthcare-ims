/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : PageResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Stable JSON shape for paged lists (patients, staff, images,
 *               audit), independent of Spring Data's internal Page format.
 *  Design ref : TRD 7.4 (page, size, sort), CWK1 Table 12
 *  Traces to  : FR13, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.common.web;

import java.util.List;

/**
 * One page of results.
 *
 * @param content       items on this page
 * @param page          zero-based page number
 * @param size          requested page size
 * @param totalElements number of matching items across all pages
 * @param totalPages    number of pages
 * @param <T>           item type
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    /**
     * @param content       items on this page
     * @param page          zero-based page number
     * @param size          page size (must be positive)
     * @param totalElements total matching items
     * @param <T>           item type
     * @return the page, with totalPages computed
     */
    public static <T> PageResponse<T> of(List<T> content, int page, int size, long totalElements) {
        int totalPages = size <= 0 ? 0 : (int) ((totalElements + size - 1) / size);
        return new PageResponse<>(List.copyOf(content), page, size, totalElements, totalPages);
    }
}
