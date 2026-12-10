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
| Metrics and alerts for the outbox backlog and the dead-letter queues (today: ERROR log lines and the RabbitMQ management UI) | No monitoring stack in the prototype | ADR-P4 |
