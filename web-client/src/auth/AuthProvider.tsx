/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AuthProvider.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Holds the signed-in session, logs in through auth-service,
 *               signs out on 401 or when the token expires, and hands the
 *               token to the HTTP layer.
 *  Design ref : TRD 12 (AuthContext, axios 401 handling)
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */

import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { configureAuth } from '../api/http';
import { login as loginRequest } from '../api/authApi';
import type { Session } from '../types/auth';
import { AuthContext, type AuthContextValue, type LogoutReason } from './authContext';
import { clearSession, loadSession, saveSession } from './sessionStorage';

/** Provides {@link AuthContext} to the app. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(() => loadSession());
  const [logoutReason, setLogoutReason] = useState<LogoutReason | null>(null);
  const sessionRef = useRef<Session | null>(session);

  const logout = useCallback((reason: LogoutReason = 'user') => {
    clearSession();
    sessionRef.current = null;
    setSession(null);
    setLogoutReason(reason);
  }, []);

  const login = useCallback(async (username: string, password: string) => {
    const issued = await loginRequest({ username, password });
    saveSession(issued);
    sessionRef.current = issued;
    setSession(issued);
    setLogoutReason(null);
    return issued;
  }, []);

  // The HTTP layer reads the token through this hook on every request.
  useEffect(() => {
    configureAuth({
      getToken: () => sessionRef.current?.token ?? null,
      onUnauthorized: () => logout('expired'),
    });
  }, [logout]);

  // Sign out when the token expires, even if the user makes no request.
  useEffect(() => {
    if (!session) return undefined;
    const remainingMs = new Date(session.expiresAt).getTime() - Date.now();
    const timer = window.setTimeout(() => logout('expired'), Math.max(remainingMs, 0));
    return () => window.clearTimeout(timer);
  }, [session, logout]);

  const value = useMemo<AuthContextValue>(
    () => ({ session, logoutReason, login, logout }),
    [session, logoutReason, login, logout],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
