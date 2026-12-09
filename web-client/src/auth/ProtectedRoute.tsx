/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : ProtectedRoute.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Route guard: no session sends the user to /login (and back
 *               afterwards); a role that is not allowed goes to /access-denied.
 *  Design ref : TRD 12 (ProtectedRoute with allowed roles)
 *  Traces to  : FR4
 * ============================================================================
 */

import { Navigate, Outlet, useLocation } from 'react-router';
import type { Role } from '../types/common';
import { useAuth } from './useAuth';

interface ProtectedRouteProps {
  /** Roles that may open the nested routes. */
  roles: readonly Role[];
}

/** Wraps nested routes; renders them only for an allowed role. */
export function ProtectedRoute({ roles }: ProtectedRouteProps) {
  const { session } = useAuth();
  const location = useLocation();
  if (!session) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  if (!roles.includes(session.role)) {
    return <Navigate to="/access-denied" replace />; // Traces: FR4 (wrong role)
  }
  return <Outlet />;
}
