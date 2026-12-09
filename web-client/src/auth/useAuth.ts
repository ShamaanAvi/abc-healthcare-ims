/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : useAuth.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Hooks to read the session.
 *  Design ref : TRD 12 (AuthContext)
 *  Traces to  : FR4
 * ============================================================================
 */

import { useContext } from 'react';
import { AuthContext, type AuthContextValue } from './authContext';
import type { Session } from '../types/auth';

/** @returns the auth context; throws if used outside AuthProvider */
export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) {
    throw new Error('useAuth must be used inside <AuthProvider>');
  }
  return value;
}

/** @returns the session; only for pages behind ProtectedRoute */
export function useSession(): Session {
  const { session } = useAuth();
  if (!session) {
    throw new Error('useSession used on a page without ProtectedRoute');
  }
  return session;
}
