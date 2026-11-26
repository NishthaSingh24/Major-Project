# Security Checklist (Phase 11)

| Control | Implementation & Evidence | Status |
|---|---|---|
| **Password Hashing** | `BCryptPasswordEncoder` in `SecurityConfig`; verified `$2a$`/`$2b$` prefix in `AuthAndRbacTests` | Verified |
| **JWT Signing & Expiry** | HMAC-SHA256 via `jjwt` `0.12.6` (`JwtService`), `JWT_SECRET` >= 32 chars from env, configurable `expirationMs` | Verified |
| **Deny-by-Default & RBAC** | `SecurityConfig` permits only `/actuator/health`, `/api/auth/login`, `/api/auth/register`; `@EnableMethodSecurity` + `@PreAuthorize` | Verified |
| **Registration Privilege Escalation** | `RegisterRequest` excludes `role`; `AuthService.registerEmployee` hardcodes `Role.EMPLOYEE`; tested with `"role":"ADMIN"` in payload | Verified |
| **IDOR / Incident Privacy** | `IncidentService.requireCanView` & `IncidentEmbeddingService.appendRoleVisibilityFilter` restrict `EMPLOYEE` to own incidents (`403` on others) | Verified |
| **Input Validation & Safe Errors** | Jakarta `@Valid` on DTOs; `GlobalExceptionHandler` returns `ApiErrorResponse` without stack traces | Verified |
| **File Upload Restrictions** | `DocumentTextExtractor` allows only `.md`, `.txt`, `.pdf` up to 5 MB; content is never executed | Verified |
| **Prompt Injection Defense** | `<untrusted_incident_data>` & `<untrusted_retrieved_context>` delimiters + strict JSON & enum validation + fallback | Verified |
| **Secret Hygiene** | `.env` in `.gitignore`; `.env.example` has placeholders only; no secrets in frontend code | Verified |
| **Log Hygiene** | Logs record IDs/emails/actions only; no passwords, JWT tokens, or raw document bodies logged | Verified |
