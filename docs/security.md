# Security Checklist

- [ ] Keep Supabase service-role/secret keys only in trusted server environments.
- [ ] Never place secrets in Android assets, source code, GitHub Actions logs, or `NEXT_PUBLIC_*` variables.
- [ ] Enable RLS on every exposed public table.
- [ ] Grant Data API access explicitly and minimally; grants and RLS are separate controls.
- [ ] Keep booking state transitions, fare calculation, driver assignment, and payment recording server-side.
- [ ] Verify admin authorization on the server for every privileged action.
- [ ] Restrict maps and other API keys by application, API, and environment.
- [ ] Request location only when needed and explain its use to drivers.
- [ ] Limit retention and access to precise location history.
- [ ] Keep private driver documents in a private storage bucket with narrow policies.
- [ ] Test cross-account access, booking concurrency, invalid state transitions, and privilege escalation.
- [ ] Publish privacy policy, terms, data retention rules, and support contact before public release.

The current repository is an early development scaffold. This checklist is not a security certification.
