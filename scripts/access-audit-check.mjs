#!/usr/bin/env node
/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : scripts
 *  File       : access-audit-check.mjs
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Full-stack check of the role/ownership matrix and of audit
 *               coverage through the gateway. Calls every public endpoint as
 *               anonymous, expired-token, admin, doctor, radiologist, the
 *               owning patient and another patient; checks what patients see
 *               (own records only, no drafts, no owner ID in a 403); then
 *               checks that the expected READ and DENIED audit records
 *               arrive, including while audit-service is stopped. Writes
 *               nothing except audit records and logins: writes that a role
 *               may make are sent with an invalid body and must fail with
 *               400 or 404, proving the role check passed.
 *  Design ref : Remediation R05, TRD Section 6 and 7, ADR-P4, ADR-P6
 *  Traces to  : FR4, FR8, FR9, FR12, FR13, FR15, NFR2
 * ============================================================================
 *
 * Usage (repository root, stack running, Node 22+):
 *   node scripts/access-audit-check.mjs
 *   OUTAGE=0 node scripts/access-audit-check.mjs   # skip stopping containers
 * Exit code = number of failed checks.
 */
import { createHmac } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';

const API = process.env.API ?? 'http://localhost:8080';
const OUTAGE = process.env.OUTAGE !== '0';
const AUDIT_WAIT_MS = 15000;
const OWN_PATIENT = 100000; // paul.patient (seed)
const OTHER_PATIENT = 100001; // priya.patient (seed)
const DOCTOR_STAFF_ID = 500000; // dana.doctor (seed)
const MISSING_ID = 999999;

let failures = 0;
const pass = (label) => console.log(`  PASS  ${label}`);
const fail = (label) => { console.log(`  FAIL  ${label}`); failures += 1; };
const info = (label) => console.log(`  INFO  ${label}`);
const check = (label, ok, detail = '') => (ok ? pass(label) : fail(detail ? `${label} (${detail})` : label));
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function call(method, path, token, body) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  let payload;
  if (body instanceof FormData) {
    payload = body;
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  const response = await fetch(API + path, { method, headers, body: payload });
  const text = await response.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { /* binary or plain text */ }
  return { status: response.status, json, text };
}

async function login(username, password) {
  const result = await call('POST', '/api/auth/login', null, { username, password });
  if (result.status !== 200) throw new Error(`login ${username} failed with ${result.status} (is the stack up?)`);
  return result.json;
}

function envValue(name) {
  if (!existsSync('.env')) return null;
  const line = readFileSync('.env', 'utf8').split(/\r?\n/).find((entry) => entry.startsWith(`${name}=`));
  return line ? line.slice(name.length + 1) : null;
}

/** HS256 token with the stack's own secret, issued and expired in the past. */
function expiredToken(secret, userId) {
  const part = (value) => Buffer.from(JSON.stringify(value)).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  const unsigned = `${part({ alg: 'HS256' })}.${part({ sub: String(userId), username: 'admin', role: 'ADMIN', iat: now - 7200, exp: now - 3600 })}`;
  return `${unsigned}.${createHmac('sha256', secret).update(unsigned).digest('base64url')}`;
}

function docker(...args) {
  execFileSync('docker', args, { stdio: 'ignore' });
}

async function waitHealthy(container) {
  for (let attempt = 0; attempt < 120; attempt += 1) {
    const state = execFileSync('docker', ['inspect', '-f', '{{.State.Health.Status}}', container]).toString().trim();
    if (state === 'healthy') return true;
    await sleep(1000);
  }
  return false;
}

// ---------------------------------------------------------------------------
console.log(`Access and audit check against ${API}`);
// 2 s margin: the host clock and the Docker VM clock may differ slightly
const sinceNow = () => new Date(Date.now() - 2000).toISOString();
const startedAt = sinceNow();
const admin = await login('admin', 'Admin@123');
const doctor = await login('dana.doctor', 'Doctor@123');
const radiologist = await login('raj.radiologist', 'Radio@123');
const paul = await login('paul.patient', 'Patient@123');
const priya = await login('priya.patient', 'Patient@123');

// Fixtures owned by paul (seed): one confirmed and one draft report, images, tasks
const reports = (await call('GET', `/api/reports?patientId=${OWN_PATIENT}`, admin.token)).json ?? [];
const confirmed = reports.find((report) => report.status === 'CONFIRMED');
const draft = reports.find((report) => report.status === 'DRAFT');
const images = (await call('GET', `/api/images?patientId=${OWN_PATIENT}`, admin.token)).json?.content ?? [];
const tasks = (await call('GET', `/api/workflow/tasks?patientId=${OWN_PATIENT}`, admin.token)).json ?? [];
if (!confirmed || !draft || images.length === 0 || tasks.length === 0) {
  console.error('ACCESS CHECK ABORTED: seed data for patient 100000 (one confirmed and one draft report, images, tasks) is missing');
  process.exit(100);
}
const image = images[0].id;

const secret = envValue('JWT_SECRET');
const expired = secret ? expiredToken(secret, admin.userId) : null;
const callers = {
  anonymous: null,
  expired,
  ADMIN: admin.token,
  DOCTOR: doctor.token,
  RADIOLOGIST: radiologist.token,
  'PATIENT(own)': paul.token,
  'PATIENT(other)': priya.token,
};
const ROLE_COLUMNS = ['ADMIN', 'DOCTOR', 'RADIOLOGIST', 'PATIENT(own)', 'PATIENT(other)'];

// Writes: request-shape validation (@Valid, required multipart parts) runs before the role
// check, so a refused role is tested with a well-formed body (aimed at a missing record, so
// even a broken role check could change nothing real) and an allowed role with a malformed
// one (must get 400 or 404: role check passed, nothing written).
const ADDRESS = { line1: '1 Test Street', city: 'Kingston', postcode: 'KT1 1AA', country: 'UK' };
const PERSON = { fullName: 'Access Check', address: ADDRESS, dateOfBirth: '1990-01-01', email: 'access.check@example.test' };
const write = (valid) => ({ probe: {}, valid });
const upload = (withFile) => () => {
  const form = new FormData();
  form.append('patientId', String(MISSING_ID));
  form.append('modality', 'CT');
  form.append('diseaseCategory', 'OTHER');
  if (withFile) form.append('file', new Blob([Buffer.from('89504e470d0a1a0a', 'hex')], { type: 'image/png' }), 'probe.png');
  return form;
};

// Each row: method, path, body, expected status per role column. 'ok' = any 2xx.
// anonymous and expired always expect 401.
const MATRIX = [
  ['GET', '/api/auth/me', undefined, ['ok', 'ok', 'ok', 'ok', 'ok']],
  ['GET', '/api/patients', undefined, ['ok', 'ok', 'ok', 403, 403]],
  ['GET', `/api/patients/${OWN_PATIENT}`, undefined, ['ok', 'ok', 'ok', 'ok', 403]],
  ['GET', `/api/patients/${OWN_PATIENT}/history`, undefined, ['ok', 'ok', 'ok', 'ok', 403]],
  ['GET', `/api/patients/${OWN_PATIENT}/exists`, undefined, ['ok', 'ok', 'ok', 403, 403]],
  ['GET', '/api/patients/count', undefined, ['ok', 403, 403, 403, 403]],
  ['POST', '/api/patients', write({ ...PERSON, username: 'access.check', password: 'Check@12345' }), [400, 403, 403, 403, 403]],
  ['PUT', `/api/patients/${MISSING_ID}`, write(PERSON), [400, 403, 403, 403, 403]],
  ['DELETE', `/api/patients/${MISSING_ID}`, undefined, [404, 403, 403, 403, 403]],
  ['GET', '/api/staff', undefined, ['ok', 403, 403, 403, 403]],
  ['GET', `/api/staff/${DOCTOR_STAFF_ID}`, undefined, ['ok', 'ok', 'ok', 403, 403]],
  ['GET', '/api/staff/count', undefined, ['ok', 403, 403, 403, 403]],
  ['POST', '/api/staff', write({ ...PERSON, staffType: 'DOCTOR', registrationNumber: 'GMC-CHECK', username: 'access.staff', password: 'Check@12345' }), [400, 403, 403, 403, 403]],
  ['PUT', `/api/staff/${MISSING_ID}`, write(PERSON), [400, 403, 403, 403, 403]],
  ['DELETE', `/api/staff/${MISSING_ID}`, undefined, [404, 403, 403, 403, 403]],
  ['GET', `/api/images?patientId=${OWN_PATIENT}`, undefined, ['ok', 'ok', 'ok', 'ok', 403]],
  ['GET', '/api/images', undefined, ['ok', 'ok', 'ok', 'ok', 'ok']],
  ['GET', `/api/images/${image}`, undefined, ['ok', 'ok', 'ok', 'ok', 403]],
  ['GET', `/api/images/${image}/content`, undefined, ['ok', 'ok', 'ok', 'ok', 403]],
  ['POST', '/api/images', { probe: upload(false), valid: upload(true) }, [400, 403, 400, 403, 403]],
  ['GET', `/api/workflow/tasks?patientId=${OWN_PATIENT}`, undefined, ['ok', 'ok', 'ok', 'ok', 403]],
  ['GET', '/api/workflow/tasks', undefined, [400, 400, 400, 'ok', 'ok']],
  ['GET', `/api/workflow/tasks/${tasks[0].id}`, undefined, ['ok', 'ok', 'ok', 403, 403]],
  ['POST', '/api/workflow/tasks', write({ patientId: MISSING_ID }), [400, 400, 403, 403, 403]],
  ['GET', `/api/reports?patientId=${OWN_PATIENT}`, undefined, ['ok', 'ok', 'ok', 'ok', 403]],
  ['GET', '/api/reports', undefined, ['ok', 'ok', 'ok', 'ok', 'ok']],
  ['GET', `/api/reports/${confirmed.id}`, undefined, ['ok', 'ok', 'ok', 'ok', 403]],
  ['GET', `/api/reports/${draft.id}`, undefined, ['ok', 'ok', 'ok', 404, 403]],
  ['GET', '/api/reports/pending', undefined, [403, 'ok', 403, 403, 403]],
  ['POST', '/api/reports', write({ imageId: '00000000-0000-4000-8000-0000000fffff', findings: 'x', diagnosis: 'y' }), [403, 403, 400, 403, 403]],
  ['PUT', `/api/reports/${draft.id}`, write({ findings: 'x', diagnosis: 'y' }), [403, 403, 400, 403, 403]],
  ['PUT', `/api/reports/${confirmed.id}/confirm`, undefined, [403, 409, 403, 403, 403]],
  ['GET', `/api/billing/patients/${OWN_PATIENT}`, undefined, ['ok', 'ok', 403, 'ok', 403]],
  ['GET', '/api/billing/summary', undefined, ['ok', 403, 403, 403, 403]],
  ['GET', '/api/billing/tariff', undefined, ['ok', 'ok', 'ok', 'ok', 'ok']],
  ['GET', '/api/audit', undefined, ['ok', 403, 403, 403, 403]],
];

const matches = (expected, status) => (expected === 'ok' ? status >= 200 && status < 300 : status === expected);

console.log(`\n==> 1. Role and ownership matrix (${MATRIX.length} endpoints x ${Object.keys(callers).length} callers)`);
if (!expired) info('JWT_SECRET not found in .env: expired-token column skipped');
for (const [method, path, body, expectations] of MATRIX) {
  for (const [caller, token] of Object.entries(callers)) {
    if (caller === 'expired' && !token) continue;
    const expected = caller === 'anonymous' || caller === 'expired' ? 401 : expectations[ROLE_COLUMNS.indexOf(caller)];
    const allowed = expected !== 401 && expected !== 403;
    const chosen = body && typeof body === 'object' && 'probe' in body ? (allowed ? body.probe : body.valid) : body;
    const requestBody = typeof chosen === 'function' ? chosen() : chosen;
    const { status } = await call(method, path, token, requestBody);
    check(`${caller.padEnd(15)} ${method} ${path} -> ${status}`, matches(expected, status), `expected ${expected}`);
  }
}

console.log('\n==> 2. What a patient sees');
const paulReports = (await call('GET', '/api/reports', paul.token)).json ?? [];
check('patient report list: own patient ID only', paulReports.every((report) => report.patientId === OWN_PATIENT));
check('patient report list: CONFIRMED only', paulReports.every((report) => report.status === 'CONFIRMED') && paulReports.length > 0);
const paulDrafts = (await call('GET', '/api/reports?status=DRAFT', paul.token)).json ?? [];
check('patient asking for DRAFT reports gets an empty list', Array.isArray(paulDrafts) && paulDrafts.length === 0);
const paulImages = (await call('GET', '/api/images', paul.token)).json?.content ?? [];
check('patient image list: own patient ID only', paulImages.length > 0 && paulImages.every((entry) => entry.patientId === OWN_PATIENT));
const priyaImages = (await call('GET', '/api/images', priya.token)).json?.content ?? [];
check('other patient image list: none of patient 100000', priyaImages.every((entry) => entry.patientId === OTHER_PATIENT));
const history = (await call('GET', `/api/patients/${OWN_PATIENT}/history`, paul.token)).json;
const reportEntries = (history?.entries ?? []).filter((entry) => entry.type === 'REPORT');
check('patient history: report entries are CONFIRMED only', reportEntries.length > 0 && reportEntries.every((entry) => !/DRAFT/.test(entry.description)));
check('patient history: draft findings and diagnosis absent', !JSON.stringify(history).includes(draft.diagnosis));
const reportRefusal = await call('GET', `/api/reports/${confirmed.id}`, priya.token);
check('403 for another patient\'s report does not name the owner', reportRefusal.status === 403 && !reportRefusal.text.includes(String(OWN_PATIENT)));
const imageRefusal = await call('GET', `/api/images/${image}`, priya.token);
check('403 for another patient\'s image does not name the owner', imageRefusal.status === 403 && !imageRefusal.text.includes(String(OWN_PATIENT)));
const revise = await call('PUT', `/api/reports/${draft.id}`, doctor.token, { findings: 'x', diagnosis: 'y' });
check('doctor cannot revise a draft', revise.status === 403);
const confirmByRadiologist = await call('PUT', `/api/reports/${draft.id}/confirm`, radiologist.token);
check('radiologist cannot confirm', confirmByRadiologist.status === 403);

// ---------------------------------------------------------------------------
async function auditSince(since, filter = '') {
  const result = await call('GET', `/api/audit?size=200${filter}`, admin.token);
  return (result.json?.content ?? []).filter((record) => record.occurredAt >= since);
}

async function expectAudit(label, since, predicate, filter = '') {
  const deadline = Date.now() + AUDIT_WAIT_MS;
  for (;;) {
    const found = (await auditSince(since, filter)).find(predicate);
    if (found) { pass(`${label} (${found.action} ${found.resourceType} ${found.resourceId ?? ''} by user ${found.actorId}, ${found.sourceService})`); return found; }
    if (Date.now() > deadline) { fail(`${label}: no matching audit record within ${AUDIT_WAIT_MS / 1000} s`); return null; }
    await sleep(500);
  }
}

const search = await call('GET', `/api/patients?q=${OWN_PATIENT}`, doctor.token);
check('doctor searching by patient ID finds the patient', search.status === 200 && search.json?.content?.[0]?.id === OWN_PATIENT);

console.log('\n==> 3. Audit records for the calls above');
await expectAudit('ownership refusal: other patient opening a report', startedAt,
  (r) => r.action === 'DENIED' && r.actorId === priya.userId && r.resourceType === 'REPORT' && r.resourceId === String(confirmed.id) && r.patientId === OWN_PATIENT, '&action=DENIED');
await expectAudit('ownership refusal: other patient opening a history', startedAt,
  (r) => r.action === 'DENIED' && r.actorId === priya.userId && r.resourceType === 'PATIENT' && r.patientId === OWN_PATIENT, '&action=DENIED');
await expectAudit('role refusal: patient calling an admin endpoint', startedAt,
  (r) => r.action === 'DENIED' && r.actorId === paul.userId && r.resourceType === 'ENDPOINT' && r.resourceId === 'GET /api/patients/count', '&action=DENIED');
await expectAudit('role refusal: patient reading the audit trail (audited by audit-service)', startedAt,
  (r) => r.action === 'DENIED' && r.actorId === paul.userId && r.resourceType === 'ENDPOINT' && r.resourceId === 'GET /api/audit', '&action=DENIED');
await expectAudit('role refusal: doctor revising a draft', startedAt,
  (r) => r.action === 'DENIED' && r.actorId === doctor.userId && r.resourceType === 'ENDPOINT' && r.resourceId === `PUT /api/reports/${draft.id}`, '&action=DENIED');
await expectAudit('staff search: READ per listed patient', startedAt,
  (r) => r.action === 'READ' && r.actorId === doctor.userId && r.resourceType === 'PATIENT' && r.resourceId === 'search' && r.patientId === OWN_PATIENT, `&patientId=${OWN_PATIENT}`);
await expectAudit('pending drafts: READ per patient with a draft', startedAt,
  (r) => r.action === 'READ' && r.actorId === doctor.userId && r.resourceType === 'REPORT' && r.resourceId === 'pending' && r.patientId === OWN_PATIENT, `&patientId=${OWN_PATIENT}`);
await expectAudit('staff image list without patient filter: READ per patient', startedAt,
  (r) => r.action === 'READ' && r.actorId === radiologist.userId && r.resourceType === 'IMAGE' && r.resourceId === 'query' && r.patientId === OWN_PATIENT, `&patientId=${OWN_PATIENT}`);
await expectAudit('image download: READ of the image', startedAt,
  (r) => r.action === 'READ' && r.actorId === paul.userId && r.resourceType === 'IMAGE' && r.resourceId === image, `&patientId=${OWN_PATIENT}`);
await expectAudit('history: billing READ through the composed call', startedAt,
  (r) => r.action === 'READ' && r.actorId === paul.userId && r.resourceType === 'BILLING' && r.patientId === OWN_PATIENT, `&patientId=${OWN_PATIENT}`);
await expectAudit('login: SUCCESS recorded', startedAt,
  (r) => r.action === 'LOGIN' && r.actorId === paul.userId && r.outcome === 'SUCCESS', '&action=LOGIN');
const leaky = (await auditSince(startedAt)).filter((record) => JSON.stringify(record).includes(draft.diagnosis));
check('no audit record carries clinical text', leaky.length === 0);

// ---------------------------------------------------------------------------
if (OUTAGE) {
  console.log('\n==> 4. Audit-service stopped: requests keep their outcome, records arrive afterwards');
  const outageMark = sinceNow();
  docker('stop', 'ims-audit-service');
  const deniedDuring = await call('GET', `/api/patients/${OWN_PATIENT}`, priya.token);
  check('ownership refusal while audit-service is down -> 403', deniedDuring.status === 403);
  const readDuring = await call('GET', `/api/patients/${OWN_PATIENT}`, paul.token);
  check('own read while audit-service is down -> 200', readDuring.status === 200);
  const auditDuring = await call('GET', '/api/audit', admin.token);
  check(`audit trail itself unavailable while down -> ${auditDuring.status}`, auditDuring.status >= 500);
  docker('start', 'ims-audit-service');
  check('audit-service healthy again', await waitHealthy('ims-audit-service'));
  await expectAudit('refusal made during the outage is in the trail', outageMark,
    (r) => r.action === 'DENIED' && r.actorId === priya.userId && r.resourceType === 'PATIENT' && r.patientId === OWN_PATIENT, '&action=DENIED');
  await expectAudit('read made during the outage is in the trail', outageMark,
    (r) => r.action === 'READ' && r.actorId === paul.userId && r.resourceType === 'PATIENT' && r.patientId === OWN_PATIENT, `&patientId=${OWN_PATIENT}`);

  console.log('\n==> 5. Downstream service stopped: history degrades, ownership still applies');
  docker('stop', 'ims-diagnosis-service');
  const partial = await call('GET', `/api/patients/${OWN_PATIENT}/history`, paul.token);
  check('history with diagnosis-service down -> 200 and partial=true', partial.status === 200 && partial.json?.partial === true,
    `status ${partial.status}, partial ${partial.json?.partial}`);
  check('partial history still has tasks and costs', (partial.json?.entries ?? []).length > 0 && partial.json?.totalCost !== undefined);
  const partialDenied = await call('GET', `/api/patients/${OWN_PATIENT}/history`, priya.token);
  check('other patient still refused while diagnosis-service is down -> 403', partialDenied.status === 403);
  docker('start', 'ims-diagnosis-service');
  check('diagnosis-service healthy again', await waitHealthy('ims-diagnosis-service'));
} else {
  info('OUTAGE=0: sections 4 and 5 skipped');
}

console.log(failures === 0 ? '\nACCESS AND AUDIT CHECK PASSED' : `\nACCESS AND AUDIT CHECK FAILED: ${failures} check(s)`);
process.exit(failures);
