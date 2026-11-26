# REST API Reference

All endpoints under `/api/**` (except `POST /api/auth/login` and `POST /api/auth/register`) require `Authorization: Bearer <jwt>`.

## Authentication & Directory
| Method | Endpoint | Roles | Purpose |
|---|---|---|---|
| `POST` | `/api/auth/login` | Public | Authenticate and receive JWT |
| `POST` | `/api/auth/register` | Public | Register `EMPLOYEE` account only |
| `GET` | `/api/auth/me` | Authenticated | Current user profile & role |
| `GET` | `/api/directory/agents` | `SUPPORT_AGENT`, `ADMIN` | List active support agents |
| `GET` | `/api/directory/teams` | `SUPPORT_AGENT`, `ADMIN` | List teams |
| `GET` | `/api/admin/audit-logs` | `ADMIN` | Paginated system audit logs |

## Incidents & Workflow
| Method | Endpoint | Roles | Purpose |
|---|---|---|---|
| `POST` | `/api/incidents` | `EMPLOYEE`, `SUPPORT_AGENT`, `ADMIN` | Create incident (triggers SLA + async AI) |
| `GET` | `/api/incidents` | All 4 roles (scoped) | Paginated/filtered list |
| `GET` | `/api/incidents/{id}` | Scoped | Incident detail |
| `PATCH` | `/api/incidents/{id}` | `EMPLOYEE` (own `NEW`/`ASSIGNED`), `SUPPORT_AGENT`, `ADMIN` | Update fields |
| `POST` | `/api/incidents/{id}/assign` | `SUPPORT_AGENT`, `ADMIN` | Assign agent/team (`NEW -> ASSIGNED`) |
| `POST` | `/api/incidents/{id}/status` | `SUPPORT_AGENT`, `ADMIN` | Validated state transition |
| `POST` | `/api/incidents/{id}/comments` | `EMPLOYEE`, `SUPPORT_AGENT`, `ADMIN` | Add public or internal comment |
| `GET` | `/api/incidents/{id}/comments` | Scoped | List permitted comments |
| `GET` | `/api/incidents/{id}/history` | Scoped | Paginated audit history |
| `POST` | `/api/incidents/{id}/resolution-review` | `ADMIN` | Approve/reject resolution for knowledge reuse |

## SLA & Notifications
| Method | Endpoint | Roles | Purpose |
|---|---|---|---|
| `GET` | `/api/sla/policies` | Authenticated | List P1–P4 SLA policies |
| `GET` | `/api/incidents/{id}/sla` | Scoped | Incident SLA deadlines & status |
| `POST` | `/api/dev/sla/run-now` | `ADMIN` (`dev` profile only) | Trigger SLA evaluation with optional `offsetMinutes` |
| `GET` | `/api/notifications` | Authenticated | List own notifications |
| `GET` | `/api/notifications/unread-count` | Authenticated | Unread notification count |
| `POST` | `/api/notifications/{id}/read` | Authenticated (owner) | Mark one read |
| `POST` | `/api/notifications/read-all` | Authenticated | Mark all read |

## AI Classification, Semantic Search, Knowledge & RAG
| Method | Endpoint | Roles | Purpose |
|---|---|---|---|
| `GET` | `/api/ai/health` | `SUPPORT_AGENT`, `ADMIN`, `MANAGEMENT` | Ollama availability & model status |
| `POST` | `/api/incidents/{id}/ai/classify` | `SUPPORT_AGENT`, `ADMIN` | Run/rerun classification |
| `GET` | `/api/incidents/{id}/ai/suggestions` | `SUPPORT_AGENT`, `ADMIN` | List AI suggestions |
| `POST` | `/api/incidents/{id}/ai/suggestions/{sid}/review` | `SUPPORT_AGENT`, `ADMIN` | Accept/reject classification |
| `GET` | `/api/incidents/similar` | All 4 roles (scoped) | Semantic similar-incident search |
| `GET` | `/api/incidents/{id}/similar` | Scoped | Similar incidents for `{id}` |
| `POST` | `/api/incidents/{id}/embed` | `SUPPORT_AGENT`, `ADMIN` | Generate/refresh embedding |
| `POST` | `/api/knowledge/sources` | `ADMIN` | Upload `.md`/`.txt`/`.pdf` & index |
| `GET` | `/api/knowledge/sources` | `ADMIN` | List knowledge sources & status |
| `DELETE` | `/api/knowledge/sources/{id}` | `ADMIN` | Delete source & chunks |
| `POST` | `/api/incidents/{id}/ai/resolution-assist` | `SUPPORT_AGENT`, `ADMIN` | Grounded RAG resolution assist |
| `POST` | `/api/incidents/{id}/ai/suggestions/{sid}/feedback` | `SUPPORT_AGENT`, `ADMIN` | Mark helpful / not helpful |
