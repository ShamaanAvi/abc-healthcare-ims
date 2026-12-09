/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : Layout.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Frame of every signed-in page: skip link, nav bar, main area.
 *  Design ref : TRD 12 (UX, WCAG basics)
 *  Traces to  : FR14
 * ============================================================================
 */

import { Outlet } from 'react-router';
import { NavBar } from './NavBar';

/** Shared layout for the protected routes. */
export function Layout() {
  return (
    <>
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-50 focus:rounded focus:bg-white focus:px-3 focus:py-2"
      >
        Skip to content
      </a>
      <NavBar />
      <main id="main" className="mx-auto max-w-6xl px-4 py-6">
        <Outlet />
      </main>
    </>
  );
}
