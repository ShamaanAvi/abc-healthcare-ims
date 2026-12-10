/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : PageResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Generic page wrapper used by every list endpoint.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.util.List;

/**
 * One page of results.
 *
 * @param content       items on this page
 * @param page          zero-based page number
 * @param size          requested page size
 * @param totalElements number of matching items over all pages
 * @param totalPages    number of pages
 * @param <T>           item type
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    /**
     * Tells whether another page follows this one.
     *
     * @return {@code true} if a later page exists
     */
    public boolean hasNext() {
        return page + 1 < totalPages;
    }
}
