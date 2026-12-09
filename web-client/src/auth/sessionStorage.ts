/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : sessionStorage.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Keeps the session in the browser's sessionStorage (cleared
 *               when the tab closes) and drops it once the token expires.
 *  Design ref : TRD 6 (JWT, 60-minute expiry)
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */

import { ROLES } from '../types/common';
import type { Session } from '../types/auth';

const SESSION_KEY = 'ims.session';

function isSession(value: unknown): value is Session {
  if (typeof value !== 'object' || value === null) return false;
  const candidate = value as Partial<Session>;
  return (
    typeof candidate.token === 'string' &&
    typeof candidate.expiresAt === 'string' &&
    typeof candidate.username === 'string' &&
    typeof candidate.role === 'string' &&
    (ROLES as readonly string[]).includes(candidate.role)
  );
}

/**
 * @param session the session to check
 * @param now     current time (for tests)
 * @returns true once the token's expiry time has passed
 */
export function isExpired(session: Session, now: Date = new Date()): boolean {
  return new Date(session.expiresAt).getTime() <= now.getTime();
}

/** @returns the stored, unexpired session, or null */
export function loadSession(): Session | null {
  const raw = window.sessionStorage.getItem(SESSION_KEY);
  if (!raw) return null;
  try {
    const parsed: unknown = JSON.parse(raw);
    if (isSession(parsed) && !isExpired(parsed)) {
      return parsed;
    }
  } catch {
    // corrupt value: fall through and clear it
  }
  window.sessionStorage.removeItem(SESSION_KEY);
  return null;
}

export function saveSession(session: Session): void {
  window.sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
}

export function clearSession(): void {
  window.sessionStorage.removeItem(SESSION_KEY);
}
