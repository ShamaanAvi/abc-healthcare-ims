/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : vite.config.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Vite build and dev server (port 5173) with React and Tailwind
 *               plugins; Vitest settings (jsdom, setup file).
 *  Design ref : TRD Section 12
 *  Traces to  : FR14
 * ============================================================================
 */
/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: { port: 5173, strictPort: true },
  preview: { port: 5173, strictPort: true },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    css: false,
    globals: true,
    // Form tests type with user-event; on a busy machine (the whole Docker
    // stack running) the patient form test can take over 15 s.
    testTimeout: 30000,
  },
});
