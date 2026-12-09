/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : NotFoundPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Shown for an unknown URL.
 *  Design ref : TRD 12
 *  Traces to  : NFR-Q2
 * ============================================================================
 */

import { Link } from 'react-router';

export function NotFoundPage() {
  return (
    <div className="card mx-auto mt-10 max-w-lg text-center">
      <h1 className="text-2xl font-semibold">Page not found</h1>
      <p className="mt-2 text-slate-700">There is no page at this address.</p>
      <Link to="/" className="btn-primary mt-5">
        Go to my start page
      </Link>
    </div>
  );
}
