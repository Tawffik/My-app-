#!/usr/bin/env python3
"""Generate app/src/main/java/com/cyberos/app/data/NotionCuratedLibrary.kt from a
Notion vault export (Obsidian-style markdown with frontmatter).

Input: the vault's "08 Databases/Writeups Library" and "08 Databases/Tips and Tricks"
folders. Only rows with a real outbound http(s) link are importable; rows whose only
reference is a private Notion URL are counted and skipped.

Quality bar (matches the app's high-signal curation rule):
  - Writeups: priority S ("most important") and A ("high value") only.
  - Tips: rating fire ("strong") and star ("good") only.
Everything is deduplicated against the hand-written CuratedWriteupLibrary.kt by
normalized URL, and internally by normalized URL.

Usage: python3 scripts/notion_curated_import.py /path/to/vault [manifest.json]
The optional manifest is a PRIVATE audit file (source URL + notion_id + snapshot
date per imported entry). Keep it out of the repo; it is for review only.
Prints import statistics; writes the generated Kotlin file (never hand-edit it).
"""
import os
import re
import sys
import json
from urllib.parse import urlsplit, urlunsplit, parse_qsl, urlencode

FRONT_RE = re.compile(r"^([A-Za-z_]+):\s*(.*)$")
LINK_RE = re.compile(r'"(https?://[^"]+)"')

AI_KEYS = ("ai", "llm", "prompt injection", "agent", "genai")
AUTHN_KEYS = ("auth bypass", "session", "oauth", "jwt", "saml", "account takeover",
              "authentication", "password reset", "2fa", "mfa", "sso", "otp")
AUTHZ_KEYS = ("idor", "bola", "access control", "privilege", "authorization", "bac")
API_KEYS = ("api", "graphql", "bola", "rest")
CLOUD_KEYS = ("cloud", "aws", "azure", "gcp", "s3", "iam", "kubernetes", "k8s")
MOBILE_KEYS = ("android", "ios", "mobile", "apk")
OSINT_KEYS = ("recon", "osint", "subdomain", "dork", "exposure")
WEB_KEYS = ("xss", "csrf", "ssrf", "xxe", "sqli", "sql injection", "dom", "cache",
            "smuggling", "cors", "prototype pollution", "upload", "clickjacking",
            "web cache", "desync", "injection", "rce", "lfi", "rfi", "ssti", "open redirect")


def norm_url(u: str) -> str:
    u = u.strip()
    if not u:
        return ""
    try:
        p = urlsplit(u)
        q = [(k, v) for k, v in parse_qsl(p.query) if not k.lower().startswith("utm_")]
        path = p.path.rstrip("/")
        return urlunsplit((p.scheme.lower(), p.netloc.lower(), path, urlencode(q), "")).lower()
    except Exception:
        return u.lower()


def parse_frontmatter(path: str) -> dict:
    fields = {}
    with open(path, encoding="utf-8") as f:
        text = f.read()
    if not text.startswith("---"):
        return fields
    end = text.find("\n---", 3)
    if end == -1:
        return fields
    for line in text[3:end].splitlines():
        m = FRONT_RE.match(line.strip())
        if not m:
            continue
        key, val = m.group(1), m.group(2).strip()
        if len(val) >= 2 and val.startswith('"') and val.endswith('"'):
            val = val[1:-1]
        fields[key] = val
    # body (for tips: How It Works section)
    body = text[end + 4:] if end != -1 else ""
    fields["_body"] = body
    return fields


def map_category(vuln_type: str, title: str) -> str:
    t = (vuln_type + " " + title).lower()
    if any(k in t for k in AI_KEYS):
        return "AI Security"
    if any(k in t for k in MOBILE_KEYS):
        return "Mobile"
    if any(k in t for k in CLOUD_KEYS):
        return "Cloud"
    if any(k in t for k in AUTHN_KEYS):
        return "Authentication"
    if any(k in t for k in AUTHZ_KEYS):
        return "Authorization"
    if any(k in t for k in API_KEYS):
        return "API Security"
    if any(k in t for k in OSINT_KEYS):
        return "OSINT"
    if any(k in t for k in WEB_KEYS):
        return "Web Security"
    return "Bug Bounty"


def vuln_tags(vuln_type: str) -> list:
    out = []
    for part in re.split(r"[,/]", vuln_type):
        p = part.strip().strip('"').strip().lower()
        if p and len(p) <= 40:
            out.append(re.sub(r"\s+", "-", p))
    return out[:5]


def kt_escape(s: str) -> str:
    return s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$").replace("\n", " ").strip()


def truncate(s: str, n: int) -> str:
    s = re.sub(r"\s+", " ", s).strip()
    return s if len(s) <= n else s[: n - 1].rstrip() + "…"


def collect(folder: str) -> list:
    rows = []
    if not os.path.isdir(folder):
        return rows
    for name in sorted(os.listdir(folder)):
        # Skip the generated "Database - X.md" index note: it is not a row
        # (no notion_id), and counting it inflates totals/no-link stats.
        if name.endswith(".md") and not name.startswith("Database - "):
            rows.append(parse_frontmatter(os.path.join(folder, name)))
    return rows


def main() -> None:
    vault = sys.argv[1]
    repo = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

    # Existing hand-curated links for dedup.
    existing = set()
    with open(os.path.join(repo, "app/src/main/java/com/cyberos/app/data/CuratedWriteupLibrary.kt"),
              encoding="utf-8") as f:
        for m in LINK_RE.finditer(f.read()):
            existing.add(norm_url(m.group(1)))

    stats = {"existing_hand_curated": len(existing)}

    # ---- Writeups ----
    writeups = collect(os.path.join(vault, "08 Databases", "Writeups Library"))
    stats["writeups_total"] = len(writeups)
    w_entries, seen = [], set()
    skipped = {"no_link": 0, "priority": 0, "dup_existing": 0, "dup_internal": 0}
    for r in writeups:
        link = r.get("Link", "").strip()
        if not link.startswith("http"):
            skipped["no_link"] += 1
            continue
        prio = r.get("Priority", "")
        if not (prio.startswith("S") or prio.startswith("A")):
            skipped["priority"] += 1
            continue
        n = norm_url(link)
        if n in existing:
            skipped["dup_existing"] += 1
            continue
        if n in seen:
            skipped["dup_internal"] += 1
            continue
        seen.add(n)
        vtype = r.get("Vulnerability_Type", "")
        cat = map_category(vtype, r.get("title", ""))
        tags = ["writeup", "notion"] + vuln_tags(vtype)
        tags.append("priority-s" if prio.startswith("S") else "priority-a")
        summary = r.get("Summary", "") or f"Curated from the personal writeups library ({cat})."
        w_entries.append({
            "title": r.get("title", "Untitled"),
            "link": link, "category": cat,
            "tags": sorted(set(tags)),
            "summary": truncate(summary, 220),
            "_notion_id": r.get("notion_id", ""),
            "_priority": prio,
        })
    stats["writeups_imported"] = len(w_entries)
    stats["writeups_skipped"] = skipped

    # ---- Tips ----
    tips = collect(os.path.join(vault, "08 Databases", "Tips and Tricks"))
    stats["tips_total"] = len(tips)
    t_entries = []
    tskipped = {"no_link": 0, "rating": 0, "dup_existing": 0, "dup_internal": 0, "dup_writeup": 0}
    for r in tips:
        link = r.get("Source", "").strip()
        if not link.startswith("http"):
            tskipped["no_link"] += 1
            continue
        rating = r.get("Rating", "")
        if not ("🔥" in rating or "⭐" in rating):
            tskipped["rating"] += 1
            continue
        n = norm_url(link)
        if n in existing:
            tskipped["dup_existing"] += 1
            continue
        if n in seen:
            tskipped["dup_writeup"] += 1
            continue
        if n in {norm_url(e["link"]) for e in t_entries}:
            tskipped["dup_internal"] += 1
            continue
        cat_field = r.get("Category", "")
        tags = ["tips", "notion"] + vuln_tags(cat_field)
        if "🔥" in rating:
            tags.append("strong")
        body = r.get("_body", "")
        m = re.search(r"##\s*How It Works\s*\n(.*?)(\n##|\Z)", body, re.S)
        how = m.group(1) if m else ""
        how = re.sub(r"[#*>`\[\]]", "", how)
        summary = how if how.strip() else f"Field tip ({cat_field.strip() or 'general'}) from the personal tips library."
        t_entries.append({
            "title": r.get("title", "Untitled tip"),
            "link": link, "category": "Tips",
            "tags": sorted(set(tags)),
            "summary": truncate(summary, 220),
            "_notion_id": r.get("notion_id", ""),
            "_rating": rating,
        })
    stats["tips_imported"] = len(t_entries)
    stats["tips_skipped"] = tskipped

    # ---- Emit Kotlin ----
    lines = [
        "package com.cyberos.app.data",
        "",
        "/**",
        " * GENERATED by scripts/notion_curated_import.py from the owner's private",
        " * Notion vault export (Writeups Library + Tips and Tricks databases).",
        " * Do not hand-edit; regenerate from a fresh vault export instead.",
        " *",
        " * Quality bar: S/A-priority writeups and fire/star-rated tips only,",
        " * URL-deduplicated against CuratedWriteupLibrary and internally.",
        " */",
        "object NotionCuratedLibrary {",
        "",
        "    val WRITEUPS: List<CuratedWriteupLibrary.Entry> = listOf(",
    ]
    for e in w_entries:
        lines.append("        CuratedWriteupLibrary.Entry(")
        lines.append(f'            "{kt_escape(e["title"])}",')
        lines.append(f'            "{kt_escape(e["link"])}",')
        lines.append(f'            "{e["category"]}",')
        lines.append("            listOf(" + ", ".join(f'"{t}"' for t in e["tags"]) + "),")
        lines.append(f'            "{kt_escape(e["summary"])}"')
        lines.append("        ),")
    lines.append("    )")
    lines.append("")
    lines.append("    val TIPS: List<CuratedWriteupLibrary.Entry> = listOf(")
    for e in t_entries:
        lines.append("        CuratedWriteupLibrary.Entry(")
        lines.append(f'            "{kt_escape(e["title"])}",')
        lines.append(f'            "{kt_escape(e["link"])}",')
        lines.append(f'            "{e["category"]}",')
        lines.append("            listOf(" + ", ".join(f'"{t}"' for t in e["tags"]) + "),")
        lines.append(f'            "{kt_escape(e["summary"])}"')
        lines.append("        ),")
    lines.append("    )")
    lines.append("}")
    out = os.path.join(repo, "app/src/main/java/com/cyberos/app/data/NotionCuratedLibrary.kt")
    with open(out, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    if len(sys.argv) > 2:
        manifest = {
            "snapshot": "Notion vault export 2026-11-26 (NotionVault-v4)",
            "generated_by": "scripts/notion_curated_import.py",
            "writeups": [
                {"title": e["title"], "source_url": e["link"],
                 "notion_id": e["_notion_id"], "priority": e["_priority"]}
                for e in w_entries
            ],
            "tips": [
                {"title": e["title"], "source_url": e["link"],
                 "notion_id": e["_notion_id"], "rating": e["_rating"]}
                for e in t_entries
            ],
            "stats": stats,
        }
        with open(sys.argv[2], "w", encoding="utf-8") as f:
            json.dump(manifest, f, indent=2, ensure_ascii=False)
        print("wrote manifest", sys.argv[2])

    print(json.dumps(stats, indent=2, ensure_ascii=False))
    print("wrote", out)


if __name__ == "__main__":
    main()
