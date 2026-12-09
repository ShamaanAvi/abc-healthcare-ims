/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : toastContext.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Context and types for toast messages.
 *  Design ref : TRD 12 (toast component)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */

import { createContext } from 'react';

export type ToastKind = 'success' | 'error' | 'info';

export interface Toast {
  id: number;
  kind: ToastKind;
  message: string;
}

export interface ToastContextValue {
  notify: (kind: ToastKind, message: string) => void;
}

export const ToastContext = createContext<ToastContextValue | null>(null);
