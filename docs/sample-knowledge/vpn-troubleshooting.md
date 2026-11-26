# VPN Troubleshooting Guide (Fictional Demo Knowledge)

> **Disclaimer**: Fictional demo document for B.Tech MVP evaluation — not a real company procedure.

## Symptom: Corporate VPN disconnects every 10 minutes
Frequent disconnects on the EU or US VPN gateways are commonly caused by expired client certificates, UDP/4500 packet drops on home routers, or split-tunnel DNS timeouts.

## Resolution Steps
1. Ask the user to switch the VPN client transport from UDP to TCP fallback (port 443).
2. Confirm the user's VPN client certificate has not expired and renew via the self-service portal if needed.
3. Check `vpn-gateway` health and active tunnel count for gateway saturation.
4. Advise the user to flush local DNS cache and reconnect to the secondary regional gateway.
