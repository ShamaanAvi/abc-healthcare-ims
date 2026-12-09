# Design-to-Code Traceability

This table links each CWK1 requirement and design element to the code that implements it, the endpoint or event that exposes it, and the test that proves it. It is updated at the end of every implementation task (see `CLAUDE.md`, Definition of done).

CWK1 diagrams referenced below are in `docs/architecture/` (for example `class.png` is CWK1 Fig. 3, `component.png` is CWK1 Fig. 2).

| FR / NFR | CWK1 design ref | Module | Class / interface | Endpoint / event | Test |
|---|---|---|---|---|---|
| FR4, NFR1 | TRD 6, ADR-P2 | ims-common | `JwtService`, `JwtClaims`, `JwtProperties`, `InvalidTokenException` | HS256 verification used by gateway and every service | `JwtServiceTest` |
| FR4 | CWK1 ADR-05 (defence in depth) | ims-common | `JwtAuthenticationFilter`, `ImsSecurityConfigurer`, `ImsSecurityAutoConfiguration`, `JsonSecurityErrorHandler`, `ImsSecurityProperties` | 401/403 `ApiError` JSON in every service; `@PreAuthorize` enabled | `ImsCommonAutoConfigurationTest` |
| FR4 | CWK1 Fig. 1 (actors), PRD 4 | ims-common | `Roles`, `AuthenticatedUser`, `CurrentUser` | JWT `role` claim | `AuthenticatedUserTest` |
| FR4, NFR2, FR15 | TRD 6 (ownership rule) | ims-common | `AuthenticatedUser.canAccessPatient`, `PatientAccessGuard` | 403 + `AuditEvent(DENIED)` on `audit.<service>` | `AuthenticatedUserTest`, `PatientAccessGuardTest`, `ImsCommonAutoConfigurationTest` |
| FR7, FR10 | CWK1 Fig. 2 (broker), Fig. 4, Fig. 5 | ims-common | `EventRouting`, `CommonRabbitConfig`, `ImageUploadedEvent`, `ReportDraftedEvent`, `ReportConfirmedEvent`, `TaskRecordedEvent` | exchange `ims.events`, DLX `ims.dlx`, keys `image.uploaded`, `report.drafted`, `report.confirmed`, `task.recorded` | (consumers in Phase 5) |
| FR15 | CWK1 Fig. 2 (audit) | ims-common | `AuditEvent`, `AuditAction`, `AuditPublisher` (interface), `RabbitAuditPublisher` | routing key `audit.<service>` | `RabbitAuditPublisherTest` |
| NFR-Q2, C-7 | CWK1 Table 12, TRD 11 | ims-common | `ApiError`, `ImsException`, `NotFoundException`, `ConflictException`, `ForbiddenException`, `ValidationException`, `DownstreamServiceException`, `GlobalExceptionHandler` | uniform error JSON 400/401/403/404/409/500/502 | `ImsCommonAutoConfigurationTest` |
| S-4 | CWK1 Fig. 2 (shared component) | ims-common | `ImsJwtAutoConfiguration`, `ImsWebAutoConfiguration`, `ImsSecurityAutoConfiguration`, `ImsAuditAutoConfiguration`, `AutoConfiguration.imports` | added by Maven dependency only | `ImsCommonAutoConfigurationTest` |
| S-5, FR4 | TRD 8 | ims-common | `TokenRelay` | forwards `Authorization` and `X-Correlation-Id` on service-to-service calls | (used from Phase 3) |
| S-3, NFR-Q2 | TRD 16 | ims-common, api-gateway | `CorrelationId`, `CorrelationIdFilter`, `RequestLoggingFilter` | `X-Correlation-Id` header, one access-log line per request | `RequestLoggingFilterTest`, `ImsCommonAutoConfigurationTest` |
| FR4, FR14, S-3 | CWK1 Fig. 2 (API gateway), TRD 7.2 | api-gateway | `ApiGatewayApplication`, `JwtGatewayFilter`, `application.yml` routes | `/api/{auth,patients,staff,images,workflow,reports,billing,audit}/**` on :8080; only `POST /api/auth/login` is public | `JwtGatewayFilterTest`, `ApiGatewayApplicationTest` |
| NFR-Q2 | TRD 11 | api-gateway | `ApiErrorWriter`, `GatewayErrorHandler` | `ApiError` for no route (404), service not registered (503), unreachable (502), timeout (504) | `ApiGatewayApplicationTest` |
| FR5 | TRD 7.2 | api-gateway | `RequestSize` default filter (50 MB) | upload size limit at the edge | (Phase 4) |
| S-3, NFR5 | CWK1 Fig. 2 (service registry), TRD 7.1 | discovery-server | `DiscoveryServerApplication` | Eureka dashboard :8761 | Gate 1 (manual: `API-GATEWAY` registered) |
| FR4, NFR1 | CWK1 Fig. 3 (`UserAccount`), TRD 7.3 | auth-service | `UserAccount`, `Role`, `UserAccountRepository` | table `user_account` in `auth_db` (BCrypt hash, unique username and personId) | `UserAccountTest` |
| FR4, NFR1 | CWK1 Fig. 2 (IAuthAPI), ADR-P2 | auth-service | `TokenIssuer`, `IssuedToken`, `AuthConfig` (`BCryptPasswordEncoder`) | HS256 JWT, 60-minute expiry, claims `sub, username, role, personId` | `TokenIssuerTest` |
| FR4, FR15 | CWK1 Fig. 2 (IAuthAPI), Table 12 | auth-service | `AuthController`, `AuthService` (interface), `AuthServiceImpl`, `AuthenticationResult`, `LoginRequest`, `LoginResponse` | `POST /api/auth/login` (public), `GET /api/auth/me`; `AuditEvent(LOGIN)` SUCCESS / FAILURE / DENIED | `AuthServiceImplTest`, `AuthApiIntegrationTest` |
| FR1, FR2, FR3 | TRD 7.3 (internal endpoints) | auth-service | `InternalUserController`, `CreateUserRequest`, `UserAccountResponse`, `UserAccountMapper` | `POST /internal/users` (201/409/400/403), `PUT /internal/users/person/{personId}/disable` (204/404) | `AuthServiceImplTest`, `AuthApiIntegrationTest` |
| FR4, S-2 | PRD Section 9 (seed data) | auth-service | `SeedUsersRunner` | 6 demo accounts with fixed personIds 100000-100002, 500000-500001 | `AuthApiIntegrationTest.seed_createsSixDemoAccounts` |
| FR4, C-7 | TRD 11 | ims-common | `UnauthorizedException` | 401 `ApiError` for failed logins | `AuthApiIntegrationTest` |
| NFR7 | TRD 2 (springdoc) | ims-common | `ImsOpenApiAutoConfiguration` | `/swagger-ui.html` with "Bearer JWT" Authorize button | (manual: Swagger UI on :8081) |
