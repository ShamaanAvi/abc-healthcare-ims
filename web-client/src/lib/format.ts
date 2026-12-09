/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : format.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Display helpers: money in pounds, dates and times in UK
 *               format, enum values as words.
 *  Design ref : TRD 12 (UX)
 *  Traces to  : FR10, FR12
 * ============================================================================
 */

const MONEY = new Intl.NumberFormat('en-GB', { style: 'currency', currency: 'GBP' });
const DATE = new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
const DATE_TIME = new Intl.DateTimeFormat('en-GB', {
  day: '2-digit',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

/** @returns e.g. "£252.00", or a dash when unknown */
export function formatMoney(amount: number | null | undefined): string {
  return amount === null || amount === undefined ? '-' : MONEY.format(amount);
}

/** @param iso ISO date or instant  @returns e.g. "07 Dec 2026" */
export function formatDate(iso: string | null | undefined): string {
  return iso ? DATE.format(new Date(iso)) : '-';
}

/** @param iso ISO instant  @returns e.g. "07 Dec 2026, 10:00" (local time) */
export function formatDateTime(iso: string | null | undefined): string {
  return iso ? DATE_TIME.format(new Date(iso)) : '-';
}

/** @returns "LUNG_CANCER" as "Lung cancer"; "XRAY" and "CT" stay as they are */
export function humanize(value: string): string {
  if (value === 'XRAY') return 'X-ray';
  if (value.length <= 3) return value;
  const words = value.toLowerCase().split('_').join(' ');
  return words.charAt(0).toUpperCase() + words.slice(1);
}
