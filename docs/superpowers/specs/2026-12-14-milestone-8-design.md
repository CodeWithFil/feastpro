# Milestone 8: prova generale (design breve)

## Intent
The rehearsal with real waiters, monitors and the festival network can only be run by people on site. This
milestone prepares everything that makes it useful and repeatable, and leaves the findings to be fixed after.
Done when the rehearsal checklist can be run end to end by someone who did not write the code.

## Approaches considered
- **A (chosen): PowerShell scripts against the running server + a written checklist.** Same shell as the other
  scripts, no new dependency, runs from the cash PC or any PC on the network. Cost: not covered by `mvnw verify`;
  proven by hand on a throwaway database.
- B: a Java HTTP load test in CI. Duplicates `LoadTest` and adds ~80 s of BCrypt to every verify, and still does not
  cross the real network.
- C: a browser-driven test tool (Playwright). A new heavy dependency for a one-off event.

## Parts
1. `scripts/FestProClient.ps1`: shared helpers (login with CSRF, API calls, optional skip of the certificate check
   for a self-signed test certificate).
2. `scripts/rehearsal-seed.ps1`: creates a festival "Prova generale" with a zone, 60 tables, a menu (one product
   unavailable), N waiters with random PINs, a cashier and the two stations with random passwords. Writes the
   credentials to `rehearsal/credentials.txt` (git-ignored). It refuses to run when another festival exists unless
   `-BackupDone` is given, because activating the rehearsal festival changes what is active.
3. `scripts/rehearsal-load.ps1`: N waiters in parallel over HTTP(S) (each opens its tables and sends orders, one
   repeated send per table), plus one cashier SSE listener. Reports orders sent, errors, duplicates, POST latency
   (p50/p95/max) and the time from POST to the SSE event on the cashier (p50/p95/max), against the 2-second criterion.
4. `scripts/check-network.ps1`: addresses of this PC, whether the port answers, certificate subject and expiry from
   the TLS handshake, and whether the Windows firewall has a rule for the port.
5. `docs/REHEARSAL.md` (checklist by role: phone, cash, kitchen, bar, network cut, restart, backup/restore) and a
   manual section «Prova generale». `docs/ACCEPTANCE.md` points to it.

## Non-goals
Fixing anything the rehearsal finds (a later change, per finding); a browser-driven test; real printers.

## Safety
Seed and load scripts never print or store the admin password; credentials are generated at run time, never
committed. The rehearsal is run on a database that is backed up first and restored after (existing scripts).
