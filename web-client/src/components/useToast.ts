/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : useToast.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Hook to show toast messages.
 *  Design ref : TRD 12 (toast component)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */

import { useContext } from 'react';
import { ToastContext, type ToastContextValue } from './toastContext';

/** @returns `notify(kind, message)`; throws outside ToastProvider */
export function useToast(): ToastContextValue {
  const value = useContext(ToastContext);
  if (!value) {
    throw new Error('useToast must be used inside <ToastProvider>');
  }
  return value;
}
