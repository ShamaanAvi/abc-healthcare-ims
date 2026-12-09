/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : audit.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types for the audit log.
 *  Design ref : TRD 7.10 (AuditRecordResponse)
 *  Traces to  : FR15
 * ============================================================================
 */

export const AUDIT_ACTIONS = ['READ', 'CREATE', 'UPDATE', 'DELETE', 'DENIED', 'LOGIN'] as const;
export type AuditAction = (typeof AUDIT_ACTIONS)[number];

export interface AuditRecordResponse {
  id: number;
  eventId: string;
  occurredAt: string;
  receivedAt: string;
  actorId: number | null;
  actorRole: string | null;
  action: AuditAction;
  resourceType: string;
  resourceId: string | null;
  patientId: number | null;
  sourceService: string;
  outcome: 'SUCCESS' | 'DENIED' | 'FAILURE';
}

/** Search filters for `GET /api/audit`; empty strings mean "not set". */
export interface AuditFilters {
  patientId: string;
  action: AuditAction | '';
  from: string;
  to: string;
}
