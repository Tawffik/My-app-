#!/usr/bin/env python3
"""Build app/src/main/assets/blogs_links.json from a READ-ONLY Notion export.

Input: JSON files holding Notion query results for the Writeups Library data
source (the {"results": [...]} body of a data-source query). Nothing here calls
Notion, and nothing writes to it. Fetch the pages with any read-only means
(query-data-source, an export), then run:

    python3 scripts/notion_links_export.py ws_p0.json ws_p1.json ... \
        --out app/src/main/assets/blogs_links.json

Rules (the Kotlin side re-checks them in BlogsLinksTest):
  * only http/https URLs; tracking params (utm_*, fbclid) dropped; duplicates removed
  * kind = "blog" when the host is a blog platform / personal blog, else "link"
  * the owner's own blog is added as pinned `own` entries (verified live, see OWN)
"""
import argparse, json, re, sys
from urllib.parse import urlsplit, urlunsplit, parse_qsl, urlencode

PRIO = {"S": 0, "A": 1, "B": 2, "C": 3}
BLOG_HOSTS = ("medium.com", "blogspot.com", "substack.com", "dev.to", "github.io",
              "hashnode.dev", "wordpress.com", "ghost.io", "mirror.xyz")
# Owner's own blog. Mentioned in the Notion page "Security portfolio, blog and job
# applications"; URLs/titles read from the live blog feed (GET) on 29 Nov 2026.
OWN = [
    ("Zero Track Blog", "https://tawffik.github.io/blog/", "Blog home"),
    ("Tests that pass when the server says no: a zero-budget contract CI for a knowledge platform",
     "https://tawffik.github.io/blog/posts/zero-budget-contract-ci-negative-tests.html", "Blog post"),
    ("Testing an open-source AI bug-hunter's report integrity: what its gate catches, what it misses",
     "https://tawffik.github.io/blog/posts/gating-ai-security-agents-report-integrity.html", "Blog post"),
    ("DARPA ran 143 hours of fully autonomous AI hacking. The scoreboard hid the most important number.",
     "https://tawffik.github.io/blog/posts/aixcc-143-hours-autonomous-hacking-report-integrity.html", "Blog post"),
]

def clean_url(u):
    u = (u or "").strip()
    p = urlsplit(u)
    if p.scheme not in ("http", "https") or not p.netloc:
        return None
    q = [(k, v) for k, v in parse_qsl(p.query) if not (k.startswith("utm_") or k in ("fbclid", "gclid"))]
    return urlunsplit((p.scheme, p.netloc, p.path, urlencode(q), ""))

def norm(u):
    p = urlsplit(u); return (p.netloc.lower().removeprefix("www.") + p.path.rstrip("/") + ("?" + p.query if p.query else ""))

def kind_of(u):
    p = urlsplit(u); h = p.netloc.lower()
    if any(h == b or h.endswith("." + b) for b in BLOG_HOSTS) or h.startswith("blog.") or "/blog" in p.path.lower():
        return "blog"
    return "link"

def build(paths):
    rows, seen, skipped = [], set(), {"no_url": 0, "bad_url": 0, "dup": 0}
    for i, (t, u, c) in enumerate(OWN):
        seen.add(norm(u))
        rows.append({"id": f"own-{i}", "kind": "blog", "own": True, "title": t, "url": u, "category": c,
                     "source": "tawffik.github.io", "priority": "S", "summary": "", "published": ""})
    for path in paths:
        for r in json.load(open(path)).get("results", []):
            pr = r.get("properties", {})
            raw = (pr.get("Link") or {}).get("url")
            if not raw: skipped["no_url"] += 1; continue
            url = clean_url(raw)
            if not url: skipped["bad_url"] += 1; continue
            if norm(url) in seen: skipped["dup"] += 1; continue
            seen.add(norm(url))
            title = "".join(x.get("plain_text", "") for x in pr.get("Title", {}).get("title", [])).strip()
            if not title: title = urlsplit(url).netloc
            prio = ((pr.get("Priority") or {}).get("select") or {}).get("name", "") or ""
            cat = ((pr.get("Content Category") or {}).get("select") or {}).get("name", "") or ""
            rows.append({"id": r.get("id", ""), "kind": kind_of(url), "own": False, "title": title, "url": url,
                         "category": cat,
                         "source": "".join(x.get("plain_text", "") for x in pr.get("Source", {}).get("rich_text", [])).strip() or urlsplit(url).netloc.removeprefix("www."),
                         "priority": prio[:1] if prio[:1] in PRIO else "",
                         "summary": "".join(x.get("plain_text", "") for x in pr.get("Summary", {}).get("rich_text", [])).strip()[:240],
                         "published": (((pr.get("Published") or {}).get("date")) or {}).get("start", "") or ""})
    rows.sort(key=lambda e: (not e["own"], PRIO.get(e["priority"], 9), e["title"].lower()))
    return rows, skipped

if __name__ == "__main__":
    ap = argparse.ArgumentParser(); ap.add_argument("inputs", nargs="+"); ap.add_argument("--out", required=True)
    ap.add_argument("--generated-at", default="")
    a = ap.parse_args()
    rows, skipped = build(a.inputs)
    json.dump({"schema": 1, "source": "Notion (read-only export)", "generatedAt": a.generated_at, "entries": rows},
              open(a.out, "w"), ensure_ascii=False, indent=1)
    kinds = {k: sum(1 for r in rows if r["kind"] == k) for k in ("blog", "link")}
    print(f"wrote {len(rows)} entries {kinds}, skipped {skipped}", file=sys.stderr)
