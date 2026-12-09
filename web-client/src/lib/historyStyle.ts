/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : historyStyle.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Icon, label and colour for each history entry type
 *               (selection by switch on the type).
 *  Design ref : TRD 12 (history timeline, icons per type)
 *  Traces to  : FR12
 * ============================================================================
 */

import type { HistoryEntryType } from '../types/patient';

export interface EntryStyle {
  icon: string;
  label: string;
  badge: string;
}

/**
 * Icon and colour for an entry type (selection by switch).
 *
 * @param type history entry type
 * @returns display style
 */
export function styleFor(type: HistoryEntryType): EntryStyle {
  switch (type) {
    case 'IMAGE_UPLOAD':
      return { icon: '⬆', label: 'Image upload', badge: 'bg-sky-100 text-sky-900 ring-sky-300' };
    case 'IMAGE_REVIEW':
      return { icon: '🔍', label: 'Image review', badge: 'bg-violet-100 text-violet-900 ring-violet-300' };
    case 'REPORT_CONFIRMATION':
      return { icon: '✔', label: 'Report confirmation', badge: 'bg-emerald-100 text-emerald-900 ring-emerald-300' };
    case 'CONSULTATION':
      return { icon: '💬', label: 'Consultation', badge: 'bg-amber-100 text-amber-900 ring-amber-300' };
    case 'REPORT':
      return { icon: '📄', label: 'Diagnostic report', badge: 'bg-slate-100 text-slate-900 ring-slate-300' };
    case 'CHARGE':
      return { icon: '£', label: 'Charge', badge: 'bg-rose-100 text-rose-900 ring-rose-300' };
  }
}
