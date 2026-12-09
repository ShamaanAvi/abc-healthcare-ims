-- ============================================================================
--  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
--  Module     : infra/postgres
--  File       : init.sql
--  Author     : Shaamil
--  Created    : 2026-12-09
--  Purpose    : Creates one database per business service on first start of
--               the postgres container (mounted into
--               /docker-entrypoint-initdb.d). Tables are created later by each
--               service (JPA ddl-auto=update in the prototype).
--  Design ref : CWK1 Fig. 2 (database per service), TRD Section 10, ADR-P3
--  Traces to  : S-3, C-4
-- ============================================================================

-- Runs as POSTGRES_USER (ims), so that user owns every database.
CREATE DATABASE auth_db;
CREATE DATABASE patient_db;
CREATE DATABASE staff_db;
CREATE DATABASE imaging_db;
CREATE DATABASE workflow_db;
CREATE DATABASE diagnosis_db;
CREATE DATABASE billing_db;
CREATE DATABASE audit_db;
