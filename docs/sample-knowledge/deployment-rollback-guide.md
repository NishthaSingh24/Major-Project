# Deployment Rollback Guide (Fictional Demo Knowledge)

> **Disclaimer**: Fictional demo document for B.Tech MVP evaluation — not a real company procedure.

## When to Roll Back
Trigger a rollback when a newly deployed service exhibits sustained HTTP 5xx errors, failed health checks, or severe latency degradation within 30 minutes of release.

## Safe Rollback Steps
1. Identify the last known healthy release tag in the release registry.
2. Re-deploy the previous stable container image tag to the affected stateless service.
3. Verify `/actuator/health` returns `UP` across all running instances.
4. Notify the incident channel and attach the failing release version for postmortem review.

## Risk Notes
- Always verify whether the release included a forward-only database migration before rolling back application code.
- Never run destructive schema drops during an active incident.
