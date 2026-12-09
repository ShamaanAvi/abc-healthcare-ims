/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AdminDashboardPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Admin dashboard: stat cards for active patients, staff,
 *               total cost and charges. Each card loads on its own, so one
 *               service being down does not blank the page.
 *  Design ref : TRD 12 (/admin), CWK1 Table 12
 *  Traces to  : FR11
 * ============================================================================
 */

import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { getBillingSummary } from '../api/billingApi';
import { countPatients } from '../api/patientApi';
import { countStaff } from '../api/staffApi';
import { ErrorBanner, PageHeader } from '../components/Feedback';
import { formatMoney } from '../lib/format';
import type { BillingSummaryResponse } from '../types/billing';
import type { ApiError } from '../types/common';
import type { PatientCountResponse } from '../types/patient';
import type { StaffCountResponse } from '../types/staff';

/** A value that is loading, loaded, or failed. */
type Loadable<T> = { state: 'loading' } | { state: 'ready'; value: T } | { state: 'failed'; error: ApiError };

const LOADING = { state: 'loading' } as const;

function settle<T>(result: PromiseSettledResult<T>): Loadable<T> {
  return result.status === 'fulfilled'
    ? { state: 'ready', value: result.value }
    : { state: 'failed', error: result.reason as ApiError };
}

interface StatCardProps<T> {
  label: string;
  data: Loadable<T>;
  render: (value: T) => string;
  detail?: (value: T) => string;
}

function StatCard<T>({ label, data, render, detail }: StatCardProps<T>) {
  return (
    <section className="card" aria-busy={data.state === 'loading'}>
      <h2 className="text-sm font-medium text-slate-600">{label}</h2>
      {data.state === 'loading' && <p className="mt-2 text-3xl text-slate-400">...</p>}
      {data.state === 'ready' && (
        <>
          <p className="mt-2 text-3xl font-semibold text-slate-900">{render(data.value)}</p>
          {detail && <p className="mt-1 text-sm text-slate-600">{detail(data.value)}</p>}
        </>
      )}
      {data.state === 'failed' && <p className="mt-2 text-sm text-red-700">Unavailable: {data.error.message}</p>}
    </section>
  );
}

export function AdminDashboardPage() {
  const [patients, setPatients] = useState<Loadable<PatientCountResponse>>(LOADING);
  const [staff, setStaff] = useState<Loadable<StaffCountResponse>>(LOADING);
  const [billing, setBilling] = useState<Loadable<BillingSummaryResponse>>(LOADING);
  const [refreshing, setRefreshing] = useState(false);

  const load = useCallback(async () => {
    setRefreshing(true);
    const [patientResult, staffResult, billingResult] = await Promise.allSettled([
      countPatients(),
      countStaff(),
      getBillingSummary(),
    ]);
    setPatients(settle(patientResult));
    setStaff(settle(staffResult));
    setBilling(settle(billingResult));
    setRefreshing(false);
  }, []);

  useEffect(() => {
    // Initial load; state updates happen after the requests resolve.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void load();
  }, [load]);

  const allFailed = [patients, staff, billing].every((item) => item.state === 'failed');

  return (
    <>
      <PageHeader title="Admin dashboard">
        <button type="button" className="btn-secondary" onClick={() => void load()} disabled={refreshing}>
          {refreshing ? 'Refreshing...' : 'Refresh'}
        </button>
      </PageHeader>
      {allFailed && patients.state === 'failed' && <ErrorBanner error={patients.error} />}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Active patients" data={patients} render={(value) => String(value.activePatients)} />
        <StatCard
          label="Medical staff"
          data={staff}
          render={(value) => String(value.total)}
          detail={(value) => `${value.doctors} doctors, ${value.radiologists} radiologists`}
        />
        <StatCard
          label="Total cost (all patients)"
          data={billing}
          render={(value) => formatMoney(value.totalCost)}
          detail={(value) => `${value.patientsBilled} patients billed`}
        />
        <StatCard label="Charges recorded" data={billing} render={(value) => String(value.chargeCount)} />
      </div>
      <section className="mt-8">
        <h2 className="mb-3 text-lg font-semibold">Manage</h2>
        <ul className="flex flex-wrap gap-3">
          <li>
            <Link to="/admin/patients" className="btn-secondary">
              Patients
            </Link>
          </li>
          <li>
            <Link to="/admin/staff" className="btn-secondary">
              Doctors and radiologists
            </Link>
          </li>
          <li>
            <Link to="/radiology/upload" className="btn-secondary">
              Upload image
            </Link>
          </li>
          <li>
            <Link to="/admin/audit" className="btn-secondary">
              Audit log
            </Link>
          </li>
        </ul>
      </section>
    </>
  );
}
