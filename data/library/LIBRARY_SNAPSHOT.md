# Notion library snapshot — 2026-11-29

Ready-to-commit bundle for the CyberOS app repo (`Tawffik/My-app-`) or any agent-facing repo.
Produced from the live Notion workspace; nothing here is private.

## Files
- `notion_writeups_export.json` — 337 items, one per unique URL (deduped from 360 live rows).
  Fields: title, url, source, published (YYYY-MM-DD|null), vuln_types[], tip_category, priority, content_category, summary, read, note, notion_id, duplicate.
- `notion_resources_export.json` — 164 items. Fields: name, url, section, status, why.

## Counts (live, 2026-11-29 05:15 EET)
- Writeups: 360 rows, 337 unique URLs, 59 vuln types, 18 tip categories, 318 with a published date, 15 marked read with a note from the training repo manifest.
- Resources: 164 links across 9 sections; 156 ok, 5 blocked, 2 dead, 1 auth-wall.

## Suggested README section (paste under "Research & writeups")
```
### Curated library snapshot
- 337 deduped writeups and 164 verified resources ship as JSON under `data/library/`.
- Each writeup carries vuln types plus a computed `tip_category` (18 categories) so the
  Research screen can filter the same way the Tips screen does.
- `status` on resources is a live HTTP result (ok/blocked/dead/down/unreachable/auth-wall);
  blocked means bot-protected, not broken.
- Regenerate with the Notion snapshot task; the JSON is the contract, do not hand-edit.
```

## Suggested CHANGELOG entry
```
## 2026-11-29
- Added data/library/notion_writeups_export.json (337 deduped writeups, vuln types + tip_category,
  published dates where known, read flags with source notes).
- Added data/library/notion_resources_export.json (164 resources, 9 sections, live link status).
- Added the writeup-type -> tip-category taxonomy (18 categories, 4 new: AI/LLM, Cloud,
  Business Logic, Supply Chain). General bucket fell from 331 type mentions to 40 rows.
```

## Taxonomy (short form)
RCE · Deserialization · LFI/RFI · SSTI · File Upload · Command Injection -> **RCE**
XSS · DOM Clobbering · Mutation XSS · CSTI · CSP Bypass · CSPT · XS-Leaks · Prototype Pollution · Clickjacking -> **XSS**
SQLi · NoSQLi -> **SQLi**; SSRF -> **SSRF**; IDOR -> **IDOR**; CSRF -> **CSRF**
Auth Bypass · Account Takeover · Session Security · OAuth · OAuth/OIDC · SAML · JWT · Invitation Flows -> **Auth Bypass**
WAF Bypass · Request Smuggling · HTTP/2 Desync · Client-side Desync -> **WAF Bypass**
AI/Prompt Injection · AI Agent Security · LLM Data Exposure -> **AI/LLM**
Cloud Security · GCP · AWS · Cloud Credential Exposure -> **Cloud**
Business Logic -> **Business Logic**; Supply Chain · CI/CD Security -> **Supply Chain**
Mass Assignment · CORS · GraphQL · WebSockets · API Security · HTTP Parameter Pollution · Server-side Parameter Pollution · Method Tampering -> **API Hacking**
Reconnaissance · Information Disclosure -> **Recon**; Subdomain Takeover -> **Subdomain Enum**
Everything else -> **General**

## Provenance
- Notion: Writeups Library https://app.notion.com/p/130606107d414cb99c5c514347f52fff
- Notion: Resources Hub https://app.notion.com/p/427dac31e88081418a79eeddd58bd6ea
- Notion: Library Hub https://app.notion.com/p/Library-Hub-Writeups-Tips-Sources-29-Nov-2026-427dac31e88081b58672cb8669d0e7bf
- Notion: Taxonomy Map https://app.notion.com/p/Taxonomy-Map-Writeup-Types-Tip-Categories-427dac31e880818b9da4f29a604b0448
- Reading manifest: Tawffik/data-for-agent-training-and-improvement `meta/manifest.csv`

## Link health (pass 2, 29 Nov 2026)
- Writeups Library: 335 links checked. 224 -> 200, 90 -> 403 (bot protection, not dead), 14 -> 404, 4 -> 429, 3 -> timeout.
- 13 of the 14 404s were wrong slugs (extra words appended to a real path), fixed to the verified 200 URL: 5 PortSwigger, 3 Assetnote/SecurityLab (now slcyber.io/research), 1 HackerOne, 2 abhisec.tech, 1 arkark.dev, 1 bugs.xdavidhu.me.
- The 14th 404 is a HackerOne row already marked as a duplicate of a working row.
- Those fixes created 5 duplicate groups; each extra row is marked "🔁 نسخة مكررة من: …" in Summary. Total marked duplicates: 14. Nothing deleted or archived.
- Published dates: 12 more filled from page metadata (article:published_time / datePublished). 324/360 dated; the remaining 26 pages publish no date.
- Resources Hub: 1 real fix (Bugcrowd CrowdStream /hackers/crowdstream/ 404 -> bugcrowd.com/crowdstream 200). 5 rows are bot-blocked 403, 1 is an account dashboard (auth-wall), all annotated in Why.

## Content Category fill (29 Nov 2026)
- 148 rows had Content Category filled by a stated rule: research/report outlets (PortSwigger, Assetnote/SecurityLab, HackerOne/Bugcrowd, GitHub, labs/research hosts, researcher blogs) -> "تقرير ثغرة / بحث متخصص"; general article platforms (Medium, dev.to, Substack, YouTube, Reddit) -> "مقالات".
- 245 of the 337 exported rows now carry it. The rest were left empty on purpose rather than guessed. No other property changed and nothing was deleted.
