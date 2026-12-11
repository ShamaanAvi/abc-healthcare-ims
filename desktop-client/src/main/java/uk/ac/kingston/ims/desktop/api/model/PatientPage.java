/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : PatientPage.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : One page of GET /api/patients (PageResponse in ims-common).
 *  Design ref : TRD 7.4
 *  Traces to  : FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api.model;

import java.util.List;

/**
 * Page of patients.
 *
 * @param content       patients on this page
 * @param page          zero-based page number
 * @param size          page size
 * @param totalElements matches across all pages
 * @param totalPages    number of pages
 */
public record PatientPage(List<PatientSummary> content, int page, int size, long totalElements, int totalPages) {
}
