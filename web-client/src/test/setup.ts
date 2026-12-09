/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : setup.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Vitest setup: jest-dom matchers, clean storage between tests.
 *  Design ref : TRD 15
 *  Traces to  : NFR6
 * ============================================================================
 */

import '@testing-library/jest-dom/vitest';
import { afterEach } from 'vitest';

afterEach(() => {
  window.sessionStorage.clear();
});
