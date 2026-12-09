/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditFilter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Search criteria for the audit log; null fields are not
 *               applied.
 *  Design ref : TRD 7.10
 *  Traces to  : FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.service;

import uk.ac.kingston.ims.common.events.AuditAction;

import java.time.Instant;

/**
 * @param patientId     patient, or null
 * @param action        action, or null
 * @param fromInclusive earliest time, or null
 * @param toExclusive   upper time bound (exclusive), or null
 */
public record AuditFilter(Long patientId, AuditAction action, Instant fromInclusive, Instant toExclusive) {
}
