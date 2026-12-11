# Future work

Improvements deliberately left out of the prototype (CLAUDE.md golden rule 10). Each item names the decision record that explains why.

| Item | Why not now | Reference |
|---|---|---|
| RS256 tokens verified through JWKS, issued by a managed identity provider (for example Amazon Cognito), with short-lived access tokens and refresh tokens | Needs an identity provider; the prototype runs locally with one shared HS256 secret | ADR-P2, ADR-P6 |
| Revocation through the identity provider's session-validity endpoint, or a shared cache such as Redis, instead of the broker-fed in-memory list | New infrastructure; the event and snapshot design meets the R02 bound with the existing broker | ADR-P6 |
| Snapshot limited to accounts disabled within the last token lifetime (60 minutes) | The full list is a few bytes at prototype scale | ADR-P6 |
| Per-service RabbitMQ users allowed to publish only their own routing keys | One shared broker user is enough for a local prototype; recorded as the revocation trust boundary | ADR-P6 |
| Change-data-capture relay (for example Debezium) instead of the polling outbox relay | The polling relay is enough at prototype volume; the outbox itself is implemented (Phase 8R) | ADR-P4 |
| Orphan-file sweep: delete stored image files that have no metadata row (only a crash between storing the file and committing the metadata leaves one) | Storage cost only; no record or event refers to such a file | ADR-P4 |
| Storage migration tool between the local volume and S3 (copy, per-row size and SHA-256 verification, cut-over with rollback), and running `S3ImageStorage` against real AWS S3 (bucket with SSE-KMS, versioning, public access blocked, created by infrastructure code) | Not required while AWS deployment is out of scope (PRD 5.2); both profiles are verified locally, the S3 one on MinIO | ADR-P5, R07 |
| Deployment of the CWK1 AWS target (ECS on Fargate, RDS, Amazon MQ, Cognito, CloudFront) from infrastructure code, with a teardown | Needs an approved account and budget; the diagrams are the target design, the prototype is cloud-ready and verified locally | R07, `docs/architecture/aws.mmd` |
| Metrics and alerts for the outbox backlog and the dead-letter queues (today: ERROR log lines and the RabbitMQ management UI) | No monitoring stack in the prototype | ADR-P4 |
| TLS at the ingress and on internal links (services, PostgreSQL, RabbitMQ, MinIO); private subnets for everything but the ingress | A local Compose demo has no certificates or network segmentation; the local default is loopback-only ports instead | TRD 14 (production boundary), R04 |
| Secrets from a secret manager with rotation, instead of `.env` | No secret manager in the local stack; `DemoDefaultsGuard` refuses published values outside `IMS_ENVIRONMENT=local` | ADR-P2, R04 |
| Encryption at rest (database, broker volume, image bucket), automated backups with tested restore | Provided by the managed cloud services in the target design; not available locally | ADR-P3, ADR-P5, R04 |
| Schema migrations (Flyway) so service database logins need no DDL rights | `ddl-auto=update` is enough for the prototype; each service login owns only its own database | ADR-P3, R04 |
| One PostgreSQL instance (Amazon RDS) per service or service group, removing the shared failure domain | Memory on a student laptop; logical isolation with one login per service is implemented | ADR-P3 |
| Desktop client: one jar for both Intel and Apple Silicon Macs (jlink/jpackage images per platform), and screens for image upload and report drafting | The jar holds Windows and Linux libraries plus the build machine's; the desktop client covers login, search, history and admin totals only | R06, TRD 13a |
| Rate limiting at the API gateway (Spring Cloud Gateway `RequestRateLimiter`), as drawn in CWK1 Figure 2 | Needs a shared store such as Redis, which CLAUDE.md golden rule 10 keeps out of the prototype; the gateway's other CWK1 duties (routing, JWT validation) are implemented | `docs/cwk1-comparison.md` section 3 |
