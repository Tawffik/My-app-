# Signing key: where it is not, and what to look for

Recorded 2026-12-18. Nothing here is a secret; there is no key material in this file.

## The fact

The release signing identity for CyberOS (`CN=CyberOS, O=CyberOS, C=EG`, certificate SHA-256
`AA:29:79:D6:5B:6C:DB:DC…`) existed on whatever machine signed `CyberOS-v1.1.1.apk` on 2026-11-27.
It is **not in GitHub in any form**. Checked, each with the tool that owns the fact:

| Place | Result |
| --- | --- |
| Repository Actions secrets | `GET /repos/Tawffik/My-app-/actions/secrets` returns `total_count: 0` - the repo has no secrets at all |
| Workflows, every revision | no signing step has ever existed (`git log --all -S signingConfig -- .github` is empty) |
| Repo trees (My-app-, cyberos-download, zero-track-harness, ARTEX-estate, bounty-targets) | zero `.jks`, `.keystore`, `.p12` |
| GitHub code search, `extension:jks` over the account | 0 results |
| Deleted files in any branch history | none named jks / keystore / p12 / signing |
| Release assets, all releases | only `CyberOS-vX.apk` and `CyberOS-vX-SHA256.txt` |
| CI-built releases | debug-signed, e.g. `v1.0.64` is `CN=Android Debug` - so CI never held the release key |

A private key cannot be derived from a signed APK, so the published artefacts do not help.

## What to do

Look for a `.jks` or `.keystore` file, or a backup from around **27 November 2026**, on his own
machine, in Google Drive, or in any backup archive. If it has not turned up by **2026-12-25**, a new
key will be generated and he will be told the cost before it happens: a new signing identity means
the next release-signed build cannot install over the current one, so one uninstall, and the app's
local data goes with it.

## What happens meanwhile

The CI keeps building debug-signed APKs. They install and work; they just cannot update over a
release-signed install. Nothing is blocked by waiting.

---

بالعربي: مفتاح التوقيع (الـkeystore) مش موجود في جيت هاب بأي شكل. لو عندك ملف `.jks` أو `.keystore`
أو باك أب من حوالي ٢٧ نوفمبر على جهازك أو على درايف، ده المكان الوحيد الباقي. لو مظهرش خلال أسبوع،
هيتعمل مفتاح جديد، وقبلها هتعرف التكلفة: تسطيب من الأول مرة واحدة وبيانات الأب اللي على التليفون تروح.
