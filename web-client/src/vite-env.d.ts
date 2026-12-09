/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : vite-env.d.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types for Vite's import.meta.env (VITE_API_BASE).
 *  Design ref : TRD 12
 *  Traces to  : FR14
 * ============================================================================
 */

/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Gateway base URL, e.g. http://localhost:8080 */
  readonly VITE_API_BASE?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
