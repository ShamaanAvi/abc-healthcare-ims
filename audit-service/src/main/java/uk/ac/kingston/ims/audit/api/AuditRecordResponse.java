/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditRecordResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : JSON view of one stored audit record (IDs only, no
 *               clinical data).
 *  Design ref : TRD 7.10
 *  Traces to  : FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.api;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id            record ID
 * @param eventId       original event ID
 * @param occurredAt    when the action happened
 * @param receivedAt    when audit-service stored it
 * @param actorId       user ID of the actor, or null (system)
 * @param actorRole     role of the actor
 * @param action        READ, CREATE, UPDATE, DELETE, DENIED or LOGIN
 * @param resourceType  kind of resource
 * @param resourceId    resource ID
 * @param patientId     patient concerned, or null
 * @param sourceService service that published the event
 * @param outcome       SUCCESS, DENIED or FAILURE
 */
public record AuditRecordResponse(Long id, UUID eventId, Instant occurredAt, Instant receivedAt, Long actorId,
                                  String actorRole, String action, String resourceType, String resourceId,
                                  Long patientId, String sourceService, String outcome) {
}
