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
import { Layout } from './components/Layout';
import { HomeRedirect } from './pages/HomeRedirect';
import { NotFoundPage } from './pages/NotFoundPage';

/** All routes of the web client (TRD 12). */
export function App() {
  return (
    <Routes>
      <Route path="/" element={<HomeRedirect />} />
      <Route element={<Layout />}>
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
