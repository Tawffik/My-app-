package com.cyberos.app.methodology

/**
 * Seeded methodology templates distilled from the owner's HUNT-READY knowledge
 * modules (Notion vault, 02 Playbooks & Methodology). Each template names its
 * source module; steps are operational checklists, not vulnerability lists.
 * Creating from a template produces a normal editable methodology.
 */
object MethodologyTemplates {

    data class Template(val id: String, val title: String, val sourceModule: String, val steps: List<String>)

    val TEMPLATES: List<Template> = listOf(
        Template(
            "universal-loop",
            "Universal Hunting Experiment Loop",
            "00 — Universal Adaptive Hunting Methodology v1",
            listOf(
                "Locate the surface: feature, actor, object, state, trust boundary",
                "Build the target model: what the client sends, what the server trusts, where the security decision is made",
                "Choose the security invariant: the exact rule that must stay true (not a vulnerability name)",
                "Establish the legitimate baseline: normal authorized operation, captured for comparison",
                "Choose ONE controlled mutation: identity / object / state / representation / parser / boundary",
                "Run the smallest safe authorized experiment and record the observable signal",
                "Discriminate: test the cheapest benign explanation before calling it a finding",
                "Validate the boundary: prove unauthorized data, capability, or state change",
                "Measure impact: smallest real consequence first, then evidence-backed chains",
                "Update the model with positive AND negative evidence; pick the next highest-information experiment",
                "Stop/report when disproven, proven, unsafe, or out of scope; preserve reproducible evidence"
            )
        ),
        Template(
            "recon-surface",
            "Recon & Attack Surface Discovery",
            "17 — Recon / Exposure / Attack Surface Discovery",
            listOf(
                "Model assets as relationships: Organization → Domain → Subdomain → Host → Technology → URL → API → Object",
                "Passive discovery: certificate transparency, historical DNS, archives, search engines, public code/JS",
                "Active discovery (authorized only): DNS resolution, HTTP validation, content discovery, crawling",
                "Domain/DNS chain: Discovery → Resolution → HTTP Validation → Ownership/Scope classification",
                "Baseline every live host: status, redirects, headers, TLS, WAF, auth state, fingerprint",
                "Treat 401/403/404/redirects as states requiring explanation, not findings",
                "JS recon: extract routes, parameters, object identifiers, roles, API versions with provenance",
                "Keep Historical Surface separate from Current Surface; revalidate reachability",
                "Check hidden surface: staging, admin interfaces, alternate API versions, debug routes",
                "Correlate, don't just enumerate: ask what relationship each observation created",
                "Track confidence ladder: UNVERIFIED → CANDIDATE → CORRELATED → VALIDATED → SECURITY-RELEVANT",
                "Preserve negative evidence (dead endpoints, unrelated hosts) to avoid repeated dead ends",
                "Convert each observation: Discard / Enrich / Prioritize / Hypothesis"
            )
        ),
        Template(
            "authz-idor",
            "Authorization / IDOR / BOLA / BFLA",
            "02 — Authorization / IDOR / BOLA / BFLA Knowledge Module",
            listOf(
                "Separate authentication from authorization in the target model",
                "Map the authorization boundary: where object-level and function-level decisions happen",
                "Build the actor matrix: roles × capabilities × reachable functions",
                "Build the object ownership graph: which identity owns which objects",
                "Inventory object references: IDs in path, body, query, headers, cookies, JWT claims",
                "Establish the legitimate baseline with an account you control",
                "Mutate one variable: swap object ID to a second controlled account's object",
                "Mutate identity/context: role, tenant, function, representation",
                "Discriminate: identical empty bodies, generic success, and redirects are inconclusive",
                "Validate: prove the response returns another object's data or changes its state",
                "Record root cause as a reusable pattern (e.g. missing actor-object binding), not just the instance"
            )
        ),
        Template(
            "llm-agent",
            "LLM / Agent Application Security",
            "21 — AI / LLM / Agent Security Knowledge Module",
            listOf(
                "Classify the target: LLM application, agentic application, or extended agent system",
                "Map the security boundary: instructions vs data vs tool calls vs memory",
                "Test instruction/data separation: can retrieved content redirect the model",
                "Test tool authorization: every tool call scoped, confirmed, and least-privilege",
                "Test identity binding: model actions bound to the correct user identity",
                "Test tenant isolation: no cross-tenant retrieval or memory bleed",
                "Test state integrity: conversation/memory writes can't corrupt later behavior",
                "Test execution safety: destructive actions require human confirmation",
                "Test memory isolation: one user's memory not readable by another",
                "Test approval integrity: approvals can't be forged, replayed, or widened",
                "Test cost/resource bounds: unbounded consumption and recursive tool loops"
            )
        )
    )
}
