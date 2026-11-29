# Target Radar — CyberOS screen design

Where it lives: Bug Bounty workspace, a third chip beside **Findings** and **Programs** (`ui/bugbounty/BugBountyScreen.kt`, `section = 2`). Entry point from Home → Bug Bounty card, and from a program card ("Open in Radar").

Constraint that shapes everything: **CyberOS is offline-first**. The phone never scrapes a bounty platform. The agent runs the radar, drops a signed snapshot into app storage, and the screen renders it. That is also the safety property: the app cannot invent a target, and it cannot hunt.

## 1. Data contract

One file, `radar_snapshot.json`, in app storage (`filesDir/radar/`), plus its `sha256` pinned in `radar_manifest.json`:

```json
{
  "generated_at": "2026-11-29T00:05:04Z",
  "source_ledger_sha256": "…",
  "counts": {"ready": 0, "policy_unreadable": 0, "conflict": 0, "no_policy": 0},
  "targets": [{
    "key": "h1:fanduel", "platform": "h1", "name": "FanDuel", "url": "https://hackerone.com/fanduel",
    "priority": 87.9, "gate": "ready",
    "authz": 0.85, "dupe": 0.01, "fit": 1.0, "size_factor": 0.9, "freshness_h": 0.2,
    "policy_url": "https://www.fanduel.com/security", "policy_status": "alive",
    "safe_harbor": "full", "policy_text_chars": 6234, "policy_sha": "47fa0a94d6837b88",
    "in_scope": 20, "out_scope": 3, "carve_outs": 1,
    "conflict_examples": [], "top_class": "IDOR", "n_reports": 1
  }]
}
```

Model changes (additive, no migration of existing rows): `BugBountyProgram` gains `radarKey`, `gate`, `authz`, `policyUrl`, `safeHarbor`, `snapshotAt`, `policySha`, `priority`; `BugBountyAsset` gains `scope` (`in`/`out`) and `carveOut: Boolean`. Findings gain `radarProgramKey` so run outcomes can feed the coverage ledger back.

## 2. States

| State | Trigger | Screen |
|---|---|---|
| Fresh | snapshot age < 24 h | normal, green dot + "محدّث قبل ٣ ساعات" |
| Stale | 24–72 h | amber chip, banner "البيانات قديمة — اطلب تحديث" |
| Expired | > 72 h | red banner, **Start hunt disabled**, scope export disabled |
| Missing policy | `policy_text_chars < 200` | card shows "السياسة غير مقروءة" and cannot be started |
| Conflict | `gate = conflict` | red card, lists the two contradicting lines, no action |
| Empty | no snapshot | empty state: "مفيش لقطة رادار — شغّل الـagent وارفع الملف" |
| Tampered | sha mismatch | red full-screen: "الملف متغيّر — ارفضه" |

## 3. Screen 1 — Radar list

```
┌────────────────────────────────────────────┐
│ ←  رادار الأهداف            ⟳  ● محدّث ٣س │
│ 98 جاهز · 38 تعارض · 488 بدون سياسة        │
│ [جاهز] [سياسة غير مقروءة] [تعارض] [الكل]  │
│ [H1] [Intigriti] [YesWeHack]               │
├────────────────────────────────────────────┤
│ ┌────────────────────────────────────────┐ │
│ │ FanDuel            H1      87.9  ⬤     │ │
│ │ ▓▓▓▓▓▓▓▓░░ إذن   ▓▓▓▓▓▓▓▓▓░ ازدحام    │ │
│ │ 20 داخل النطاق · 3 خارج · 1 استبعاد    │ │
│ │ السياسة: مقروءة 6,234 حرف · full        │ │
│ │ [فتح النطاق]           [ابدأ الصيد]     │ │
│ └────────────────────────────────────────┘ │
```

Card anatomy, in priority order: program name + platform badge; priority number with a 5-segment component strip (إذن، ازدحام، ملاءمة، حداثة، حجم) where each segment is tappable and shows its raw number and why; scope counts; policy line (chars + safe-harbor); two actions.

Colour: emerald (`CyberAccent 0xFF10B981`) for ready, amber for stale, `CyberDanger 0xFFF87171` for conflict/expired. Never colour alone — each state also carries an icon and a word.

## 4. Screen 2 — Program sheet (the authorization record)

Bottom sheet, scrollable, one section per claim:

1. **البرنامج**: name, platform, link (opens in browser), bounty vs VDP.
2. **السياسة**: URL, `policy_status`, safe-harbor level in words ("حماية كاملة" / "جزئية" / "لا يوجد"), text size, short sha, last read. Button: "افتح السياسة" (BrowserLauncher, already in the app).
3. **النطاق**: in-scope list with type icons; out-of-scope entries shown struck through; carve-outs listed as "مستبعد من السياسة" with the exact line that excludes them.
4. **ليه الهدف ده؟**: the five components with their values and the rule that set them ("ازدحام ٠٫٠١ = بلاغ منشور واحد").
5. **بوابة ما قبل الصيد** (mandatory): four checkboxes — قرأت السياسة · النطاق مطابق · حد المعدل معروف · الملف مُصدَّر. All four → "ابدأ الصيد" unlocks; otherwise the button stays disabled with the reason.
6. **التصدير**: "صدّر ملف النطاق" writes `scope/<program>.txt` (the exact allowlist the harness reads) and copies the program key.

## 5. Screen 3 — Conflict detail

For `gate = conflict`, the sheet shows the contradiction side by side:

```
داخل النطاق:      indrive.com
خارج النطاق:      indrive.com
المصدر: bbscope API (2026-11-29) · السياسة الرسمية لم تُقرأ بعد
```
with one action only: "افتح البرنامج على المنصة" — the app does not decide which list wins. A human does.

## 6. Interaction rules

- No "submit report" anywhere on this screen. Findings stay in the existing flow.
- "ابدأ الصيد" only creates a local session: it stamps `startedAt`, the program key, the snapshot sha, and the scope-file hash. That stamp is what the harness reads later.
- Pull-to-refresh does not hit the network; it re-reads the snapshot file and re-verifies the sha.
- Every count on screen is derived from the snapshot, never recomputed in the app.

## 7. Copy (Arabic first, English secondary via `Lang.t`)

- Empty: "مفيش لقطة رادار. شغّل الـagent وارفع الملف." / "No radar snapshot yet."
- Stale: "البيانات أقدم من ٢٤ ساعة." / "Snapshot older than 24h."
- Unreadable policy: "لينك السياسة مش صفحة سياسة — محتاج قراءة يدوية." / "Policy URL is not a policy page."
- Conflict: "نفس الأصل مذكور داخل وخارج النطاق. راجع البرنامج قبل أي اختبار." / "Same asset listed in and out of scope."
- Gate blocked: "كمّل شيك ليست التصريح الأول." / "Finish the authorization checklist first."

## 8. Build order

1. Fixture + parser (`RadarSnapshot.kt`) with sha check and unit tests on 3 fixtures: fresh, stale, tampered.
2. List screen with the 5-segment strip; screenshot at 390 dp, RTL and LTR.
3. Program sheet + authorization checklist (local state only).
4. Scope export to `filesDir/scope/` and the started-session stamp.
5. Conflict detail.
6. Wire `radarProgramKey` into findings so the loop closes back into the ledger.

## 9. Verification

- Screenshot matrix: 390 dp phone, RTL and LTR, dark theme (the app's only theme), states fresh/stale/expired/empty/tampered.
- Contrast check on amber and danger chips against `CyberSurface 0xFF101013`.
- Accessibility: 48 dp targets, content descriptions on the component strip, no colour-only signals.
- Data test: render the real snapshot from the full sweep and confirm counts match `score_summary.json` exactly.

## 10. Fixtures (generated, ready for the parser)

`radar/export_snapshot.py out_full` writes `out_full/app/`:

- `radar_snapshot.json` (273 KB, 625 targets, sha256 in the manifest)
- `radar_manifest.json` (sha256, byte size, generated_at, gate counts)
- `fixture_stale.json` (generated_at 30 h ago)
- `fixture_tampered.json` + `fixture_tampered.sha.json` (priority changed after hashing, so the parser must reject)
- `fixture_empty.json`

Counts in the real snapshot: ready 52, conflict 38, policy_platform_only 46, policy_dead 1, no_policy 488 - identical to `score_summary.json`. The 606 `no_detail` programs are not in the snapshot: they have no scope record, so they are not targets the app may show as actionable. Fields the sweep does not have are `null`, never guessed.
