/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : authContext.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : React context object for the session (kept apart from the
 *               provider component so fast refresh works).
 *  Design ref : TRD 12 (AuthContext)
 *  Traces to  : FR4
 * ============================================================================
 */

import { createContext } from 'react';
import type { Session } from '../types/auth';

export type LogoutReason = 'user' | 'expired';

export interface AuthContextValue {
  session: Session | null;
  /** Why the last session ended; shown once on the login page. */
  logoutReason: LogoutReason | null;
  login: (username: string, password: string) => Promise<Session>;
  logout: (reason?: LogoutReason) => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);
