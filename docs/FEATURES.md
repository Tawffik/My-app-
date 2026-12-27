# CyberOS — Feature checklist

Complete inventory of shipped capabilities (v1.1.0). Useful for README readers, demos, and CV bullet mapping.

## Core loop

- [x] Daily Brief
- [x] Start today focused loop (+XP)
- [x] Full backup v3 (research + BB + paths)
- [x] Finding next-action + Needs action filter
- [x] Note → Finding
- [x] Note Preview mode
- [x] Reload curated writeups (due cards, next topic, findings, research pulse)
- [x] Offline-first local storage
- [x] English UI default (Arabic strings where wired via Lang)
- [x] GitHub Actions CI + APK releases

## Learning

- [x] Web Security Basics path
- [x] Authentication & Authorization path
- [x] Common Vulnerabilities path
- [x] Android Security path
- [x] AI Security path (OWASP LLM-oriented topics)
- [x] AI & Agent Study Lab path (6-week plan, MCP, lab method, PortSwigger/OWASP resources)
- [x] MCP & tool-poisoning + lab evidence topics in AI Security path
- [x] Web Security Bug Bounty Roadmap path
- [x] Access Control & IDOR Tricks path
- [x] Study OS path
- [x] Per-topic sections, flashcards, quizzes
- [x] Open study sources in Custom Tabs
- [x] Ask AI Tutor from topic
- [x] Create study note from topic
- [x] User-defined custom learning sections
- [x] Progress / XP completion tracking
- [x] Knowledge graph screen (topics)

## Notes vault

- [x] Create / edit / delete notes
- [x] Search (title, body, tags, folder)
- [x] Folders + folder filter
- [x] Tags + inline `#tags` + tag filter
- [x] Pin / unpin
- [x] Daily note
- [x] Templates (Security, Writeup, Lab, AI, BB Session, MOC, Concept)
- [x] Wiki links `[[Title]]`
- [x] Outgoing links panel
- [x] Backlinks panel
- [x] Create note from missing link
- [x] Link picker (insert existing note)
- [x] Notes graph (hubs, orphans, edges)
- [x] Unlinked mentions
- [x] Study mode (hide answers)
- [x] Copy as Markdown
- [x] Duplicate note
- [x] AI analyze note
- [x] Generate flashcards from note

## Research

- [x] Multi-source refresh (RSS / Atom / Markdown / link lists)
- [x] Category filters including Writeups, Tips, AI Security, Bug Bounty
- [x] Vulnerability-type filters for writeups
- [x] Curated offline writeup seed library (deduplicated)
- [x] Import pipeline from personal Notion library: S/A-priority writeups + rated tips, URL-deduped, provenance-tagged (offline regeneration via scripts/notion_curated_import.py)
- [x] Channel hub entries (X / Telegram / SecurityCipher) under Tips
- [x] Bookmark / mark read
- [x] Custom Tabs open
- [x] Share-into-app receiver
- [x] Add Finding from research item
- [x] Background ResearchSyncWorker
- [x] Incremental source sync: ETag/Last-Modified + SHA-256 checksum cache, unchanged feeds skip parsing, failures keep offline cache, per-source error state (Home → Sync & Library)
- [x] Self-update check vs GitHub Releases: version compare, APK asset + SHA-256 digest validation, cached offline answer, owner-confirmed install (no silent install)
- [x] Local video/course library: SAF picker import (reference only, no upload/cloud), metadata + course name, type/size/path validation, progress + resume player, documents open externally
- [x] Dedup + categorization helpers

## Bug Bounty workspace

- [x] Programs CRUD
- [x] Assets per program
- [x] Findings with status workflow
- [x] Linked research ids
- [x] Checklists (Web, Recon, API, LLM App)
- [x] Markdown report generator + copy (Living Standard layout: metadata block with CWE/CVSS fields, CONFIRMED / NOT EXECUTED attack-chain labels, scope + disclosure-integrity note, pre-submission checklist)
- [x] Finding metadata: CWE, CVSS 3.1 score/vector, platform rating, attack chain, scope note (optional, user-filled)
- [x] AI Report Review (BB Copilot)
- [x] Methodology templates seeded from HUNT-READY knowledge modules (universal experiment loop, recon surface, authorization/IDOR, LLM/agent)

## AI

- [x] Device-side API key vault
- [x] Configurable base URL / model
- [x] Chat modes: Normal, Teacher, Socratic, Researcher, AI Security, BB Copilot
- [x] Optional Council mode
- [x] Chat archive
- [x] Hypothesis-oriented system prompts

## Review & practice

- [x] Flashcard store + SM-2-style scheduling
- [x] Review screen
- [x] Topic quizzes
- [x] Card generation from text (AI-assisted when configured)

## Platform

- [x] WorkManager daily digest
- [x] Notification channels for research/digest
- [x] Material 3 Compose UI

## Not goals (intentionally deferred)

- Full desktop Obsidian parity (canvas plugins, live preview engine)
- Scraping Telegram/X without official APIs
- Silent auto-submit of bounty reports
- Local LLM runtime in-app (optional future)

## Home "More" options (branch feature/blogs-links)
- **Blogs and Links** (339 entries after the 2026-11-29 Notion export merge, 28 new by URL): read-only copy of the owner's Notion Writeups Library, ranked by Notion tier, own posts, recency and summary, with a visible "Why" line per card. Blog vs link split comes from the URL host (assumption). Search and S/A/B filters.
- **Target Radar**: authorization-aware queue of targets from pinned, hash-checked fixtures. The app never selects or starts a target. Empty, stale and tampered states are rendered.
- **Resources** (170 links, 10 sections; 12 added from the Notion Resources Hub export, dead links dropped): own sites and repos, labs and training, learning paths, platforms and program directories, research. Every link has its source, HTTP status and check date. Links that returned 403 or an auth wall are marked "may need a browser"; dead links were dropped. Data: `assets/resources.json`.
- **GitHub triage client** (code only, no UI yet): owner repos only, drafts only, never merge, no PUT/DELETE/PATCH. Token only from the on-device vault.

Tests: 166 JVM unit tests. CI: `Emulator smoke (manual)` builds the debug APK, boots an Android 34 emulator, opens Resources, Blogs and Links and Target Radar (`scripts/emu_navigate.sh`, asserts expected text, saves screenshots), runs 300 monkey events and fails on any FATAL EXCEPTION or ANR.

### Numbers that look different
- Home shows Research as "N new" (HomeScreen.kt, `researchPulse`): a counter of items not seen yet, not the size of a library. It is not comparable to the curated-library count in Notion (73 by the Notion agent's count). I did not trace how `researchPulse` is computed.
- Blogs and Links and Resources are static, read-only snapshots bundled in `assets/` (no live Notion call, no credential in the app).
