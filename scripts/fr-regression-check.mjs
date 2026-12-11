#!/usr/bin/env node
/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : scripts
 *  File       : fr-regression-check.mjs
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Phase 8R R08 full-stack regression of the FR1 to FR16
 *               matrix (Remediation.md section 4) through the gateway, on
 *               fresh synthetic records: patient and staff lifecycle, an MRI
 *               image/report/confirm flow, an X-ray upload and a
 *               consultation, then the bill (expected 430.00 from the
 *               tariff), history order, search, filters, counts, summary
 *               delta and audit. Checks that other scripts cover in depth
 *               (roles matrix, revocation, outbox, exposure, storage,
 *               clients) are named in the R08 evidence, not repeated here.
 *  Design ref : Remediation R08, TRD Section 7, CWK1 Fig. 4 and 5
 *  Traces to  : FR1 to FR16
 * ============================================================================
 *
 * Usage (repository root, stack running, Node 22+):
 *   node scripts/fr-regression-check.mjs
 *   API=http://host:8080 node scripts/fr-regression-check.mjs
 * Exit code = number of failed checks (100 = aborted).
 */
import { readFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';

const API = process.env.API ?? 'http://localhost:8080';
const SAMPLE_PNG = 'seed/images/ct-lung-sample.png';
const PATIENT_ID_START = 100000;
const STAFF_ID_START = 500000;
const EVENT_WAIT_MS = 30000;
const RUN = `r08${Date.now()}`;

let failures = 0;
let passes = 0;
const pass = (label) => { passes++; console.log(`  PASS  ${label}`); };
const fail = (label) => { failures++; console.log(`  FAIL  ${label}`); };
const check = (label, expected, actual) => (String(expected) === String(actual)
  ? pass(`${label} -> ${actual}`) : fail(`${label} -> expected '${expected}', got '${actual}'`));
const truthy = (label, condition, detail = '') => (condition ? pass(label) : fail(`${label} ${detail}`.trim()));
const section = (title) => console.log(`\n== ${title}`);
const abort = (reason) => { console.log(`FR REGRESSION ABORTED: ${reason}`); process.exit(100); };
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const money = (value) => Number(value).toFixed(2);

/** One value from a service database, read as the PostgreSQL superuser inside ims-postgres. */
function sql(database, query) {
  return execFileSync('docker', ['exec', 'ims-postgres', 'sh', '-c',
    'psql -X -q -tA -U "$POSTGRES_USER" -d "$1" -c "$2"', '_', database, query], { encoding: 'utf8' }).trim();
}

/** Calls the gateway; returns { status, body } with body parsed when JSON. */
async function call(method, path, token, body) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  let payload;
  if (body instanceof FormData) payload = body;
  else if (body !== undefined) { headers['Content-Type'] = 'application/json'; payload = JSON.stringify(body); }
  const response = await fetch(`${API}${path}`, { method, headers, body: payload });
  const text = await response.text();
  let parsed = text;
  try { parsed = text ? JSON.parse(text) : null; } catch { /* not JSON */ }
  return { status: response.status, body: parsed };
}
const get = (path, token) => call('GET', path, token);

async function login(username, password) {
  const result = await call('POST', '/api/auth/login', null, { username, password });
  return result.status === 200 ? result.body.token : null;
}

/** Polls until predicate(value) holds or the wait ends; returns the last value. */
async function waitFor(fetchValue, predicate) {
  const deadline = Date.now() + EVENT_WAIT_MS;
  let value = await fetchValue();
  while (!predicate(value) && Date.now() < deadline) {
    await sleep(1000);
    value = await fetchValue();
  }
  return value;
}

function uploadForm(patientId, modality, diseaseCategory) {
  const bytes = Buffer.concat([readFileSync(SAMPLE_PNG), Buffer.from(`${RUN}-${modality}`)]);
  const form = new FormData();
  form.append('patientId', String(patientId));
  form.append('modality', modality);
  form.append('diseaseCategory', diseaseCategory);
  form.append('bodyPart', 'Head');
  form.append('file', new Blob([bytes], { type: 'image/png' }), `${modality.toLowerCase()}.png`);
  return form;
}

const patientBody = (suffix, name) => ({
  fullName: name,
  address: { line1: '1 Test Street', city: 'Kingston', postcode: 'KT1 1AA', country: 'UK' },
  dateOfBirth: '1990-01-01', email: `${RUN}.${suffix}@example.test`,
  username: `${RUN}.${suffix}`, password: 'Regress@12345',
});
const staffBody = (suffix, staffType) => ({
  staffType, fullName: `Regression ${staffType} ${RUN}`, email: `${RUN}.${suffix}@example.test`,
  registrationNumber: `GMC${RUN.slice(-7)}${suffix}`, department: 'Radiology',
  specialisation: 'General', username: `${RUN}.${suffix}`, password: 'Regress@12345',
});

// ---------------------------------------------------------------------------------------------
console.log(`R08 FR regression against ${API} (run ${RUN})`);
const admin = await login('admin', 'Admin@123');
const dana = await login('dana.doctor', 'Doctor@123');
const raj = await login('raj.radiologist', 'Radio@123');
const priya = await login('priya.patient', 'Patient@123');
if (!admin || !dana || !raj || !priya) abort('a seed login failed (is the stack up with the seed?)');
const tariff = (await get('/api/billing/tariff', admin)).body;
const price = (taskType, modality) => {
  const entry = tariff.find((row) => row.taskType === taskType);
  return Number(modality ? entry.priceByModality[modality] : entry.baseCost);
};
const summaryBefore = (await get('/api/billing/summary', admin)).body;

section('FR1 register patient and authenticate');
const countBefore = (await get('/api/patients/count', admin)).body.activePatients;
const created = await call('POST', '/api/patients', admin, patientBody('main', `Regression Main ${RUN}`));
check('admin registers a patient', 201, created.status);
const patientId = created.body?.id;
if (!patientId) abort(`no patient id: ${JSON.stringify(created.body)}`);
truthy(`numeric patient ID >= ${PATIENT_ID_START} (${patientId})`, Number.isInteger(patientId) && patientId >= PATIENT_ID_START);
const second = await call('POST', '/api/patients', admin, patientBody('second', `Regression Second ${RUN}`));
check('second patient registered', 201, second.status);
const secondId = second.body?.id;
truthy(`IDs are unique (${patientId}, ${secondId})`, secondId && secondId !== patientId);
const owner = await login(`${RUN}.main`, 'Regress@12345');
truthy('new patient can log in', Boolean(owner));
const me = (await get('/api/auth/me', owner)).body;
check('account role', 'PATIENT', me?.role);
check('account linked to the patient', patientId, me?.personId);
const ownRecord = await get(`/api/patients/${patientId}`, owner);
check('patient reads own details', 200, ownRecord.status);
check('details persisted (city)', 'Kingston', ownRecord.body?.address?.city);

section('FR2 update and deactivate patient');
const updated = await call('PUT', `/api/patients/${patientId}`, admin, {
  fullName: `Regression Main ${RUN}`, address: { line1: '9 Changed Road', city: 'Kingston', postcode: 'KT1 2AB', country: 'UK' },
  dateOfBirth: '1990-01-01', email: `${RUN}.main@example.test`, conditions: ['Synthetic condition'],
});
check('admin updates the patient', 200, updated.status);
check('update persisted (address line)', '9 Changed Road', (await get(`/api/patients/${patientId}`, admin)).body?.address?.line1);
check('active count after two registrations', countBefore + 2, (await get('/api/patients/count', admin)).body.activePatients);
const secondToken = await login(`${RUN}.second`, 'Regress@12345');
check('admin deactivates the second patient', 204, (await call('DELETE', `/api/patients/${secondId}`, admin)).status);
check('active count decreases by one', countBefore + 1, (await get('/api/patients/count', admin)).body.activePatients);
check('deactivated patient login refused', 401, (await call('POST', '/api/auth/login', null, { username: `${RUN}.second`, password: 'Regress@12345' })).status);
check('deactivated patient\'s existing token refused (R02)', 401, (await get(`/api/patients/${secondId}`, secondToken)).status);
check('deactivated patient hidden from the API (PRD FR2)', 404, (await get(`/api/patients/${secondId}`, admin)).status);
check('row retained in patient_db as INACTIVE', 'INACTIVE', sql('patient_db', `SELECT status FROM patient WHERE id = ${secondId}`));

section('FR3 add, update and deactivate doctor and radiologist');
const staffCountBefore = (await get('/api/staff/count', admin)).body;
const doctor = await call('POST', '/api/staff', admin, staffBody('doc', 'DOCTOR'));
const radiologist = await call('POST', '/api/staff', admin, staffBody('rad', 'RADIOLOGIST'));
check('admin adds a doctor', 201, doctor.status);
check('admin adds a radiologist', 201, radiologist.status);
truthy(`numeric staff IDs >= ${STAFF_ID_START} (${doctor.body?.id}, ${radiologist.body?.id})`,
  doctor.body?.id >= STAFF_ID_START && radiologist.body?.id >= STAFF_ID_START && doctor.body.id !== radiologist.body.id);
check('doctor can confirm reports', true, doctor.body?.canConfirmReports);
check('radiologist cannot confirm reports', false, radiologist.body?.canConfirmReports);
const staffCountAfter = (await get('/api/staff/count', admin)).body;
check('doctor count +1', staffCountBefore.doctors + 1, staffCountAfter.doctors);
check('radiologist count +1', staffCountBefore.radiologists + 1, staffCountAfter.radiologists);
check('admin updates the radiologist', 200, (await call('PUT', `/api/staff/${radiologist.body.id}`, admin, {
  fullName: radiologist.body.fullName, email: radiologist.body.email, department: 'Imaging', specialisation: 'Neuro',
})).status);
check('update persisted (department)', 'Imaging', (await get(`/api/staff/${radiologist.body.id}`, admin)).body?.department);
const otherRadiologist = await login(`${RUN}.rad`, 'Regress@12345');
const doctorToken = await login(`${RUN}.doc`, 'Regress@12345');
truthy('new staff can log in', Boolean(otherRadiologist && doctorToken));

section('FR5, FR6 upload and classify images');
const mri = await call('POST', '/api/images', raj, uploadForm(patientId, 'MRI', 'BRAIN_CANCER'));
const xray = await call('POST', '/api/images', raj, uploadForm(patientId, 'XRAY', 'FRACTURE'));
check('MRI upload', 201, mri.status);
check('X-ray upload', 201, xray.status);
const mriId = mri.body?.id;
const xrayId = xray.body?.id;
if (!mriId || !xrayId) abort('image upload failed');
const onlyIds = (page) => (page.body?.content ?? []).map((image) => image.id).sort().join(',');
check('filter modality=MRI', mriId, onlyIds(await get(`/api/images?patientId=${patientId}&modality=MRI`, dana)));
check('filter modality=XRAY', xrayId, onlyIds(await get(`/api/images?patientId=${patientId}&modality=XRAY`, dana)));
check('filter modality=CT (none)', '', onlyIds(await get(`/api/images?patientId=${patientId}&modality=CT`, dana)));
check('filter diseaseCategory=BRAIN_CANCER', mriId, onlyIds(await get(`/api/images?patientId=${patientId}&diseaseCategory=BRAIN_CANCER`, dana)));
check('filter diseaseCategory=FRACTURE', xrayId, onlyIds(await get(`/api/images?patientId=${patientId}&diseaseCategory=FRACTURE`, dana)));
check('owner lists own images', [mriId, xrayId].sort().join(','), onlyIds(await get('/api/images', owner)));
check('other patient refused', 403, (await get(`/api/images?patientId=${patientId}`, priya)).status);
check('invalid classification rejected', 400, (await call('POST', '/api/images', raj, uploadForm(patientId, 'PET', 'OTHER'))).status);

section('FR8 draft and revise report');
const draft = await call('POST', '/api/reports', raj, { imageId: mriId, findings: 'Synthetic findings', diagnosis: 'Synthetic diagnosis' });
check('radiologist drafts a report', 201, draft.status);
const reportId = draft.body?.id;
if (!reportId) abort('report draft failed');
check('draft status', 'DRAFT', draft.body?.status);
check('author revises the draft', 200, (await call('PUT', `/api/reports/${reportId}`, raj, { findings: 'Revised synthetic findings', diagnosis: 'Revised synthetic diagnosis' })).status);
check('revision persisted', 'Revised synthetic findings', (await get(`/api/reports/${reportId}`, dana)).body?.findings);
check('another radiologist cannot revise', 403, (await call('PUT', `/api/reports/${reportId}`, otherRadiologist, { findings: 'x', diagnosis: 'y' })).status);
check('a doctor cannot revise', 403, (await call('PUT', `/api/reports/${reportId}`, dana, { findings: 'x', diagnosis: 'y' })).status);
check('owning patient cannot see the draft', 404, (await get(`/api/reports/${reportId}`, owner)).status);

section('FR9 confirm report');
const confirmed = await call('PUT', `/api/reports/${reportId}/confirm`, doctorToken);
check('new doctor confirms', 200, confirmed.status);
check('status CONFIRMED', 'CONFIRMED', confirmed.body?.status);
check('second confirmation', 409, (await call('PUT', `/api/reports/${reportId}/confirm`, dana)).status);
check('confirmed report not editable', 409, (await call('PUT', `/api/reports/${reportId}`, raj, { findings: 'x', diagnosis: 'y' })).status);
check('radiologist cannot confirm', 403, (await call('PUT', `/api/reports/${reportId}/confirm`, raj)).status);
check('owning patient now sees the report', 200, (await get(`/api/reports/${reportId}`, owner)).status);

section('FR3 deactivate a doctor who has history');
check('admin deactivates the doctor', 204, (await call('DELETE', `/api/staff/${doctor.body.id}`, admin)).status);
check('doctor count back', staffCountBefore.doctors, (await get('/api/staff/count', admin)).body.doctors);
check('deactivated doctor hidden from the API', 404, (await get(`/api/staff/${doctor.body.id}`, admin)).status);
check('row retained in staff_db as INACTIVE', 'INACTIVE', sql('staff_db', `SELECT status FROM medical_staff WHERE id = ${doctor.body.id}`));
check('report keeps confirmedBy', doctor.body.id, (await get(`/api/reports/${reportId}`, dana)).body?.confirmedBy);
const confirmationTask = (await waitFor(() => get(`/api/workflow/tasks?patientId=${patientId}`, dana),
  (result) => (result.body ?? []).some((task) => task.taskType === 'REPORT_CONFIRMATION'))).body?.find((task) => task.taskType === 'REPORT_CONFIRMATION');
check('confirmation task keeps performedBy', doctor.body.id, confirmationTask?.performedBy);
check('deactivated doctor login refused', 401, (await call('POST', '/api/auth/login', null, { username: `${RUN}.doc`, password: 'Regress@12345' })).status);
check('deactivated doctor\'s existing token refused (R02)', 401, (await get('/api/reports/pending', doctorToken)).status);

section('FR16 consultation');
const consultation = await call('POST', '/api/workflow/tasks', dana, { patientId, taskType: 'CONSULTATION', notes: 'Synthetic consultation' });
check('doctor records a consultation', 201, consultation.status);
check('radiologist cannot record one', 403, (await call('POST', '/api/workflow/tasks', raj, { patientId, taskType: 'CONSULTATION' })).status);
check('other task types only from events', 400, (await call('POST', '/api/workflow/tasks', dana, { patientId, taskType: 'IMAGE_REVIEW' })).status);

section('FR7 workflow tasks (event driven, no duplicates)');
const expectedTasks = ['CONSULTATION', 'IMAGE_REVIEW', 'IMAGE_UPLOAD', 'IMAGE_UPLOAD', 'REPORT_CONFIRMATION'];
const tasks = (await waitFor(() => get(`/api/workflow/tasks?patientId=${patientId}`, dana),
  (result) => (result.body ?? []).length >= expectedTasks.length)).body ?? [];
check('task types', expectedTasks.join(','), tasks.map((task) => task.taskType).sort().join(','));
truthy('every task time-stamped', tasks.every((task) => !Number.isNaN(Date.parse(task.timestamp))));
await sleep(3000); // late duplicates would arrive now
check('still no duplicates after a pause', expectedTasks.length, ((await get(`/api/workflow/tasks?patientId=${patientId}`, dana)).body ?? []).length);

section('FR10 costs (tariff strategies)');
const expectedTotal = price('IMAGE_UPLOAD', 'MRI') + price('IMAGE_REVIEW', 'MRI') + price('REPORT_CONFIRMATION', 'MRI')
  + price('IMAGE_UPLOAD', 'XRAY') + price('CONSULTATION');
const bill = (await waitFor(() => get(`/api/billing/patients/${patientId}`, dana),
  (result) => (result.body?.charges ?? []).length >= expectedTasks.length)).body;
check('one charge per task', expectedTasks.length, bill.charges.length);
check('no task charged twice', expectedTasks.length, new Set(bill.charges.map((charge) => charge.taskId)).size);
check('consultation charge', money(price('CONSULTATION')), money(bill.charges.find((charge) => charge.taskType === 'CONSULTATION')?.amount));
check('MRI review charge', money(price('IMAGE_REVIEW', 'MRI')), money(bill.charges.find((charge) => charge.taskType === 'IMAGE_REVIEW')?.amount));
check('patient total (MRI flow + X-ray upload + consultation)', money(expectedTotal), money(bill.totalCost));
check('owner reads own bill', 200, (await get(`/api/billing/patients/${patientId}`, owner)).status);
check('other patient refused', 403, (await get(`/api/billing/patients/${patientId}`, priya)).status);

section('FR11 counts and billing summary');
const summaryAfter = (await get('/api/billing/summary', admin)).body;
check('summary total grew by this patient\'s total', money(Number(summaryBefore.totalCost) + expectedTotal), money(summaryAfter.totalCost));
check('summary charge count grew by 5', summaryBefore.chargeCount + expectedTasks.length, summaryAfter.chargeCount);
check('summary refused to a doctor', 403, (await get('/api/billing/summary', dana)).status);
check('count refused to a patient', 403, (await get('/api/patients/count', owner)).status);

section('FR12 history');
const ascending = (await get(`/api/patients/${patientId}/history?order=asc`, owner)).body;
const descending = (await get(`/api/patients/${patientId}/history?order=desc`, dana)).body;
const times = (history) => history.entries.map((entry) => Date.parse(entry.timestamp));
truthy('ascending order', times(ascending).every((time, index, all) => index === 0 || all[index - 1] <= time));
truthy('descending order', times(descending).every((time, index, all) => index === 0 || all[index - 1] >= time));
check('history total equals the bill', money(expectedTotal), money(ascending.totalCost));
check('charged entries carry amounts', expectedTasks.length, ascending.entries.filter((entry) => entry.amount != null).length);
truthy('confirmed report listed for the owner', ascending.entries.some((entry) => entry.type === 'REPORT' && entry.reportId === reportId));
check('complete (partial=false)', false, ascending.partial);
check('other patient refused', 403, (await get(`/api/patients/${patientId}/history`, priya)).status);

section('FR13 search');
const byName = (await get(`/api/patients?q=${encodeURIComponent(`Regression Main ${RUN}`)}`, dana)).body;
check('search by name', patientId, byName?.content?.map((patient) => patient.id).join(','));
check('search by ID', patientId, (await get(`/api/patients?q=${patientId}`, dana)).body?.content?.map((patient) => patient.id).join(','));
check('patient cannot search', 403, (await get('/api/patients?q=a', owner)).status);

section('FR4, FR15 credentials and audit trail');
check('no token', 401, (await get(`/api/patients/${patientId}`)).status);
check('malformed token', 401, (await get(`/api/patients/${patientId}`, 'not.a.jwt')).status);
check('another patient reads the record', 403, (await get(`/api/patients/${patientId}`, priya)).status);
const audit = (await waitFor(() => get(`/api/audit?patientId=${patientId}&size=200`, admin),
  (result) => (result.body?.content ?? []).some((event) => event.action === 'DENIED'))).body?.content ?? [];
truthy('audit has the DENIED attempt by a patient', audit.some((event) => event.action === 'DENIED' && event.actorRole === 'PATIENT'));
truthy('audit has READs of the record', audit.some((event) => event.action === 'READ'));
truthy('audit has the image CREATE', audit.some((event) => event.action === 'CREATE' && event.resourceType === 'IMAGE'));
check('audit refused to a doctor', 403, (await get('/api/audit', dana)).status);

console.log(`\n${failures === 0 ? `ALL ${passes} FR CHECKS PASSED` : `${failures} FR CHECK(S) FAILED, ${passes} passed`}`);
process.exit(failures);
