# Postmortem: Payment Outage v2.3 (Fictional Demo Knowledge)

> **Disclaimer**: Fictional demo document for B.Tech MVP evaluation — not a real company procedure.

## Summary
On a prior release, `payment-api` returned HTTP 500 on checkout requests because a new feature flag defaulted to an unconfigured fraud-check endpoint.

## Root Cause
Missing null-safe fallback when `FRAUD_CHECK_URL` was unset in production configuration.

## Remediation & Prevention
- Rolled back `payment-api` to the previous stable build within 12 minutes.
- Added startup configuration validation for required payment environment variables.
- Added synthetic checkout smoke tests to the post-deployment pipeline.
