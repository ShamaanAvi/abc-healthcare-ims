/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : HomeRedirect.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Route '/': sends a signed-in user to their role's landing
 *               page and everyone else to the login page.
 *  Design ref : TRD 12
 *  Traces to  : FR4
 * ============================================================================
 */

import { Navigate } from 'react-router';
import { landingPathFor } from '../auth/roles';
import { useAuth } from '../auth/useAuth';

export function HomeRedirect() {
  const { session } = useAuth();
  return <Navigate to={session ? landingPathFor(session) : '/login'} replace />;
}
