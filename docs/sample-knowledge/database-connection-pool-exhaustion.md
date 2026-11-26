# Database Connection Pool Exhaustion (Fictional Demo Knowledge)

> **Disclaimer**: Fictional demo document for B.Tech MVP evaluation — not a real company procedure.

## Symptom: HikariPool-1 - Connection is not available, request timed out
When services report HikariCP pool exhaustion, long-running queries or leaked transactions are holding connections open.

## Resolution Steps
1. Inspect `pg_stat_activity` (read-only) to identify long-running or idle-in-transaction queries.
2. Check recent code changes for missing `@Transactional(readOnly = true)` or unclosed JDBC streams.
3. Temporarily increase `maximum-pool-size` only if PostgreSQL `max_connections` has headroom.

## Risk Notes
- Never terminate database processes blindly without confirming the query is non-critical.
