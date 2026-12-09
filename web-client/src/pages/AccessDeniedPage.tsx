/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AccessDeniedPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Route /access-denied: shown when the signed-in role may not
 *               open a page.
 *  Design ref : TRD 12 (access-denied page), TRD 6
 *  Traces to  : FR4
 * ============================================================================
 */

import { AccessDeniedNotice } from '../components/AccessDeniedNotice';

export function AccessDeniedPage() {
  return <AccessDeniedNotice />;
}
