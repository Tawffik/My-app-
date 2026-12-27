package com.cyberos.app.ui.lang

/**
 * Canonical UI terminology (owner rule, 2026-12-27): technical terms stay
 * English in both languages; Arabic is explanation only. So the Arabic
 * string explains around the term ("اقرأ writeup", "افتح Research") and
 * never Arabicizes the term itself (no رايت أب / أبحاث / رادار / منهجية).
 *
 * [BANNED_ARABICIZED] is enforced by TerminologyTest (source scan of the
 * ui package) and scripts/check_terminology.py.
 */
object Terms {
    const val WRITEUP = "writeup"
    const val WRITEUPS = "writeups"
    const val TIPS = "tips"
    const val TRICKS = "tricks"
    const val BLOG = "blog"
    const val BLOGS = "Blogs"
    const val BLOGS_AND_LINKS = "Blogs and Links"
    const val RESEARCH = "Research"
    const val RADAR = "Radar"
    const val TARGET_RADAR = "Target Radar"
    const val METHODOLOGY = "Methodology"
    const val METHODOLOGIES = "Methodologies"
    const val BUG_BOUNTY = "Bug Bounty"
    const val AGENTIC_AI = "Agentic AI"
    const val AGENT_COUNCIL = "Agent Council"
    const val NOTES = "Notes"
    const val SYSTEM = "System"

    /** Arabicized/transliterated technical labels that must not reappear in UI strings. */
    val BANNED_ARABICIZED: List<String> = listOf(
        "رايت أب", // writeup
        "مدونات", "مدونة", // blog(s)
        "رادار", // radar
        "منهجية", "منهجيات", // methodology/methodologies
        "باج باونتي", // bug bounty
        "أبحاث", "عناصر بحث", // research label sense; بحث as search verb stays
        "مجلس", "وكلاء", // council / agents (Agentic AI labels stay English)
        "نوتس", "نوت", // notes/note
        "ريبورت", // report
        "سيستم", // system
        "هارنس", // harness
        "سكوب", "ريكون", "الهنت", // scope / recon / hunt stage labels
        "أرتكس", // ARTEX
        "سكيلز", "نولدج", // skills / knowledge
        "لينك", // link
        "تاجات", "#تاج", // tags (bare تاج would false-positive on محتاج)
        "ماركداون", // Markdown
        "فيدز", // feeds
        "موديل", "توكن" // model / token
    )
}
