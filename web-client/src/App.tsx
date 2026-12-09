/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : App.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Route table: public login page, protected pages grouped by
 *               allowed roles (ProtectedRoute) inside the shared layout.
 *  Design ref : TRD 12 (route table)
 *  Traces to  : FR4, FR14
 * ============================================================================
 */

import { Route, Routes } from 'react-router';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { Layout } from './components/Layout';
import { ROLES } from './types/common';
import { AccessDeniedPage } from './pages/AccessDeniedPage';
import { AdminAuditPage } from './pages/AdminAuditPage';
import { AdminDashboardPage } from './pages/AdminDashboardPage';
import { AdminPatientsPage } from './pages/AdminPatientsPage';
import { AdminStaffPage } from './pages/AdminStaffPage';
import { DoctorPendingPage } from './pages/DoctorPendingPage';
import { HomeRedirect } from './pages/HomeRedirect';
import { LoginPage } from './pages/LoginPage';
import { MeRedirect } from './pages/MeRedirect';
import { NotFoundPage } from './pages/NotFoundPage';
import { PatientDetailPage } from './pages/PatientDetailPage';
import { PatientSearchPage } from './pages/PatientSearchPage';
import { RadiologyUploadPage } from './pages/RadiologyUploadPage';
import { ReportDraftPage } from './pages/ReportDraftPage';

/** All routes of the web client (TRD 12). */
export function App() {
  return (
    <Routes>
      <Route path="/" element={<HomeRedirect />} />
      <Route path="/login" element={<LoginPage />} />
      <Route element={<Layout />}>
        <Route element={<ProtectedRoute roles={['ADMIN']} />}>
          <Route path="/admin" element={<AdminDashboardPage />} />
          <Route path="/admin/patients" element={<AdminPatientsPage />} />
          <Route path="/admin/staff" element={<AdminStaffPage />} />
          <Route path="/admin/audit" element={<AdminAuditPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={['ADMIN', 'DOCTOR', 'RADIOLOGIST']} />}>
          <Route path="/patients" element={<PatientSearchPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={ROLES} />}>
          <Route path="/patients/:id" element={<PatientDetailPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={['RADIOLOGIST', 'ADMIN']} />}>
          <Route path="/radiology/upload" element={<RadiologyUploadPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={['RADIOLOGIST']} />}>
          <Route path="/radiology/reports/new" element={<ReportDraftPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={['DOCTOR']} />}>
          <Route path="/doctor/pending" element={<DoctorPendingPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={['PATIENT']} />}>
          <Route path="/me" element={<MeRedirect />} />
        </Route>
        <Route element={<ProtectedRoute roles={ROLES} />}>
          <Route path="/access-denied" element={<AccessDeniedPage />} />
        </Route>
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
