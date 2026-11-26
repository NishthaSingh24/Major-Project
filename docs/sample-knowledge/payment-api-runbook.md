# Payment API Runbook (Fictional Demo Knowledge)

> **Disclaimer**: Fictional demo document for B.Tech MVP evaluation — not a real company procedure.

## Symptom: Payment API returning HTTP 500 after deployment
When `payment-api` begins returning HTTP 500 on `/api/v1/checkout` immediately following a release:

### Triage Steps
1. Check `payment-api` application logs for `NullPointerException`, `HttpMessageNotReadableException`, or gateway config errors introduced in the latest release.
2. Verify the `PAYMENT_GATEWAY_URL` and `PAYMENT_WEBHOOK_SECRET` environment variables are present in the active deployment.
3. Check the `/actuator/health` endpoint on `payment-api` to confirm downstream connectivity.
4. If the error rate exceeds 5% for 3 consecutive minutes after a release, follow the **Deployment Rollback Guide** to revert to the previous stable version.

### Verification Checks
- Confirm HTTP 200 responses on synthetic checkout health probe.
- Confirm 5xx error rate drops below 0.5% in service metrics.

### Risk Notes
- Do not restart the database or clear payment transaction tables; only roll back the stateless `payment-api` application container.
