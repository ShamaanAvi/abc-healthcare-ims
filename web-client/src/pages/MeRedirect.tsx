/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : MeRedirect.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Route /me for a patient: opens their own history
 *               (/patients/{personId}).
 *  Design ref : TRD 12 (/me)
 *  Traces to  : FR12
 * ============================================================================
 */

import { Navigate } from 'react-router';
import { useSession } from '../auth/useAuth';
import { ErrorBanner } from '../components/Feedback';

export function MeRedirect() {
  const session = useSession();
  if (session.personId === null) {
    return <ErrorBanner error={{ status: 409, error: 'Conflict', message: 'Your login is not linked to a patient record.' }} />;
  }
  return <Navigate to={`/patients/${session.personId}`} replace />;
}
