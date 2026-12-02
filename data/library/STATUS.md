# Library status — 2026-11-29 05:15 EET

## What exists (verified against the live Notion workspace)
| Item | Count | Where |
|---|---|---|
| Writeups library rows | 360 (337 unique URLs) | Notion database 13060610-7d41-4cb9-9c5c-514347f52fff |
| Rows with vuln types | 358 (2 deliberately blank) | same |
| Rows with published date | 318 | same |
| Rows with computed Tip Category | 360 | same |
| Rows marked read + note path | 18 | same |
| Tips rows | 338 in 18 categories | Notion database 594843d9-60a3-46f9-bd9f-2de059939083 |
| Resources | 164 links, 9 sections | Notion database 427dac31-e880-8141-8a79-eeddd58bd6ea |
| Resource link health | 156 ok, 5 blocked, 2 dead, 1 auth-wall | same |
| Family index pages | 11 pages, 706 links | Notion page 3e6dac31-e880-8129-92b0-f32548e5e9e3 |
| Duplicate rows | 9 marked in Summary, none deleted | Writeups database |

## Open gaps
- 42 writeups have no published date (pages that do not publish one).
- 4 tips have an empty "How It Works"; 1 rubric row has no Source.
- 318 tips are still Status = Not started.
- 2 writeups are intentionally untagged: a row named TEST-DELETE-ME-20260919 and one with no title.
- Link statuses are bot-sensitive: parallel checking returns 403 on reddit/securitytrails/zsec/bountyindex while single checks return 200, so "blocked" means protected, not broken.

## Next steps
1. Push this bundle to the app repo and wire the Research screen to the JSON.
2. Re-run the link check sequentially (not in parallel) before any status downgrade.
3. Fill the 4 empty tips when their sources can be opened.

## Provenance
Notion Writeups Library, Resources Hub, Library Hub, Taxonomy Map. Reading manifest: Tawffik/data-for-agent-training-and-improvement meta/manifest.csv.
