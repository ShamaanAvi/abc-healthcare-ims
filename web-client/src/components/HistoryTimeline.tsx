/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : HistoryTimeline.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Date-ordered timeline of a patient's history: one icon and
 *               colour per entry type, charge amounts, and a link for the
 *               radiologist to draft a report for an image without one.
 *  Design ref : TRD 12 (/patients/:id history timeline, icons per type), CWK1 Fig. 6
 *  Traces to  : FR12
 * ============================================================================
 */

import { Link } from 'react-router';
import { formatDateTime, formatMoney, humanize } from '../lib/format';
import { styleFor } from '../lib/historyStyle';
import type { HistoryEntry } from '../types/patient';

interface HistoryTimelineProps {
  entries: HistoryEntry[];
  /** Shows "Draft report" on uploads whose image has no report yet. */
  canDraftReports: boolean;
  /** Shows "View image" on entries that reference an image. */
  onViewImage?: (imageId: string) => void;
}

export function HistoryTimeline({ entries, canDraftReports, onViewImage }: HistoryTimelineProps) {
  if (entries.length === 0) {
    return <p className="text-slate-600">No history recorded yet.</p>;
  }
  const imagesWithReport = new Set(entries.filter((entry) => entry.reportId !== null && entry.imageId).map((entry) => entry.imageId));

  return (
    <ol className="relative border-l-2 border-slate-200 pl-6">
      {entries.map((entry, index) => {
        const style = styleFor(entry.type);
        const draftable = canDraftReports && entry.type === 'IMAGE_UPLOAD' && entry.imageId && !imagesWithReport.has(entry.imageId);
        return (
          <li key={`${entry.timestamp}-${entry.type}-${entry.taskId ?? entry.reportId ?? index}`} className="relative mb-5">
            <span
              aria-hidden="true"
              className={`absolute top-0 -left-[2.3rem] flex h-8 w-8 items-center justify-center rounded-full text-sm ring-2 ${style.badge}`}
            >
              {style.icon}
            </span>
            <div className="card py-3">
              <div className="flex flex-wrap items-baseline justify-between gap-2">
                <p className="font-medium">
                  <span className="sr-only">{style.label}: </span>
                  {entry.description}
                </p>
                {entry.amount !== null && <span className="font-mono text-sm font-semibold">{formatMoney(entry.amount)}</span>}
              </div>
              <p className="mt-1 text-xs text-slate-600">
                <time dateTime={entry.timestamp}>{formatDateTime(entry.timestamp)}</time>
                {' · '}
                {humanize(entry.type)}
                {entry.taskId !== null && ` · task ${entry.taskId}`}
                {entry.reportId !== null && ` · report ${entry.reportId}`}
              </p>
              {(draftable || (onViewImage && entry.imageId && entry.type === 'IMAGE_UPLOAD')) && (
                <div className="mt-2 flex gap-4">
                  {onViewImage && entry.imageId && entry.type === 'IMAGE_UPLOAD' && (
                    <button type="button" className="btn-link" onClick={() => onViewImage(entry.imageId as string)}>
                      View image
                    </button>
                  )}
                  {draftable && (
                    <Link to={`/radiology/reports/new?imageId=${entry.imageId}`} className="btn-link">
                      Draft report
                    </Link>
                  )}
                </div>
              )}
            </div>
          </li>
        );
      })}
    </ol>
  );
}
