/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AccessDeniedNotice.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Message shown when the server refuses access (403), e.g. a
 *               patient opening another patient's record.
 *  Design ref : TRD 12 (access-denied page), PRD 10 step 7
 *  Traces to  : FR4
 * ============================================================================
 */

import { Link } from 'react-router';

interface AccessDeniedNoticeProps {
  message?: string;
  /** True when the server refused (and audited) the request; false for a page blocked by role in the browser. */
  recorded?: boolean;
}

export function AccessDeniedNotice({ message, recorded = false }: AccessDeniedNoticeProps) {
  return (
    <section role="alert" className="card mx-auto mt-10 max-w-lg border-red-300 text-center">
      <h1 className="text-2xl font-semibold text-red-800">Access denied</h1>
      <p className="mt-2 text-slate-700">You do not have permission to view this page.</p>
      {message && <p className="mt-1 text-sm text-slate-600">{message}</p>}
      {recorded && <p className="mt-1 text-sm text-slate-600">This attempt has been recorded.</p>}
      <Link to="/" className="btn-primary mt-5">
        Go to my start page
      </Link>
    </section>
  );
}
