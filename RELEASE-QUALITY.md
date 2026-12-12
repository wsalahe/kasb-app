# Release checks

- Build the release from the exact tag and verify the signer against the prior release.
- Inspect device screenshots in English and Arabic at default and 200% font scale. Run TalkBack through sign-in, dashboard, withdrawal, settings, and wall close.
- Check the production API with a disposable account. Do not submit test withdrawals. Record which checks are real and which use fixtures.
- Test offline cold start, recovery, and a real unauthorized response separately. Confirm cached balances are marked with their as-of time and cannot enable withdrawals.
- Before Play submission, publish a truthful privacy policy and document each data type, why it is used, where it goes, retention and deletion. Verify current Android target SDK and Play policy using official sources then. Listing readiness is not the same as Play approval.

## Crash-reporting proposal (no collection enabled)

First record only a bounded diagnostic on device: build version, OS major version, crash reason category, and app-owned method symbols. Never include exception text, request details, email, phone, ledger data, credentials, or device IDs. Keep the previous Android exception handler and let it control shutdown. On next start, offer the user a review and send action; do not upload by default. A production receiver needs explicit scope approval, size/abuse limits, deletion/retention rules, and to be reflected in the privacy policy and store disclosures before enabling any reporting. Do not attach a remote SDK or add tracking identifiers just for crash counts.
