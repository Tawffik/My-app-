# Repository visibility: public, and what would change it

Decided 2026-12-18. Recorded here so the reasoning survives the conversation it was made in.

## The decision

`Tawffik/My-app-` stays **public**.

## Why

1. **The download page only works with a public source.** `cyberos-download` fetches the APK from the GitHub
   release and verifies its sha256 before serving it. On a private repository that fetch returns 404, so the
   page cannot serve anything from GitHub at all - 1.1.1 was in fact being served by the alwaysdata mirror,
   not by the release. Keeping the page honest and current therefore requires the release to be publicly
   fetchable, which requires the repository to be public.
2. **The history carries no secrets.** A full audit on the morning of 2026-12-18 covered all 76 refs, 183
   commits and 2,006 objects, every branch and tag. Token shapes searched across every revision: ghp_ / gho_ /
   ghu_ / ghs_ / github_pat_, AKIA, AIza, sk-, xox[baprs]-, hf_, gsk_, nvapi-, sk-or-v1-, av1_/aiven, private
   key headers, and mongodb/postgres/redis connection strings. The only matches were test fixtures committed
   deliberately (`sk-AbCdEf...`, `SUPERSECRET99`, `hunter2hunter2`, `a@b.co`). No keystore, no `.env`, no
   credentials, no phone numbers or chat ids in any revision. Repository Actions secrets: zero.
3. **A public source is a portfolio asset.** The owner's plan includes showing this work. The source is the
   artefact; hiding it removes the thing that can be shown.

## What would reverse it

Either of these, and nothing else without a fresh decision:

- **A secret found in the history.** If any credential, key or token is ever found in any revision, the
  repository goes private the same day, and the secret is rotated before anything else is decided.
- **A licence or client constraint that makes the source confidential.** If work under a client agreement or a
  third-party licence lands in this repository, the part that must stay confidential comes out first; if that
  is not possible, the repository goes private.

## What this decision costs, stated plainly

- The source is readable by anyone. That includes `docs/`, which describes the pipeline, the gates and the
  status of the work.
- The download page depends on the public release. If the repository is ever made private, the page breaks
  until the APK is on the alwaysdata mirror at `/cyberos-dl/`, which is a manual upload by a person with
  access; the sandbox cannot do it (no sshpass, no SSH key, and the alwaysdata vault entry is not approved for
  sandbox use).
- Every release published from here is publicly fetchable, including its SHA-256 file.

## The rule that stays regardless

The page must always state the version, the publish date and the fingerprint of the build it serves, all three
from one object in `worker.js`. A stale build that cannot be told apart from a current one is the defect this
whole change exists to prevent - visibility has nothing to do with it.
