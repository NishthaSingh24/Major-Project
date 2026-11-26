# SSO Login Issues Runbook (Fictional Demo Knowledge)

> **Disclaimer**: Fictional demo document for B.Tech MVP evaluation — not a real company procedure.

## Symptom: Users see 401 / SAML Assertion Expired on SSO Login
Single Sign-On failures affecting multiple users typically indicate clock skew between the identity provider and application server, or an expired SAML/OIDC signing certificate.

## Resolution Steps
1. Check NTP synchronization on the identity-sso nodes (clock skew must be under 30 seconds).
2. Inspect the IdP metadata endpoint to confirm the active signing certificate matches the application's truststore.
3. Ask affected users to clear stale session cookies for the SSO domain and retry login.
