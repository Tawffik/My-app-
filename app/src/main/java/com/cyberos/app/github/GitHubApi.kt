package com.cyberos.app.github

import com.cyberos.app.data.BoundedRead
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Workflow(val id: Long, val name: String, val path: String)
data class Run(val id: Long, val name: String, val status: String, val conclusion: String, val branch: String, val url: String)
data class ArtifactRef(val id: Long, val name: String, val sizeBytes: Long, val expired: Boolean)

/** Transport seam so tests run without network. */
interface HttpTransport {
    fun request(method: String, url: String, headers: Map<String, String>, body: String?): HttpResult
}
data class HttpResult(val code: Int, val body: ByteArray, val location: String? = null)

class UrlConnectionTransport : HttpTransport {
    override fun request(method: String, url: String, headers: Map<String, String>, body: String?): HttpResult {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method; c.instanceFollowRedirects = false; c.connectTimeout = 15000; c.readTimeout = 30000
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }
        val code = c.responseCode
        // Hard stream cap (artifact limit + slack): metadata size claims
        // are not trusted to bound memory.
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val bytes = if (stream == null) ByteArray(0) else stream.use {
            BoundedRead.bytes(it, GitHubApi.MAX_RESPONSE_BYTES)
        } ?: throw IOException("response too large")
        return HttpResult(code, bytes, c.getHeaderField("Location"))
    }
}

class GitHubError(val code: Int, message: String) : Exception(message)

/**
 * GitHub client for the owner's own repos. Deliberately narrow:
 *  - only repos under [owner] are reachable (anything else throws before a request is made)
 *  - no merge, no contents/branch writes, no repo create/delete; the only writes are
 *    workflow_dispatch, issue create and PR create (draft by default).
 * The token comes from the on-device key vault, is sent only to api.github.com, and is never logged.
 */
class GitHubApi(
    private val owner: String,
    private val token: () -> String?,
    private val http: HttpTransport = UrlConnectionTransport()
) {
    private val base = "https://api.github.com"

    companion object {
        const val MAX_RESPONSE_BYTES = 26 * 1024 * 1024
        const val MAX_ARTIFACT_BYTES = 25L * 1024 * 1024
        const val MAX_API_BYTES = 5 * 1024 * 1024
    }

    init {
        // Owner becomes a URL path segment: validate it like the repo, or
        // "../" in the owner traverses the API path.
        require(Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})$").matches(owner)) { "bad owner name" }
    }

    private fun repoPath(repo: String): String {
        require(Regex("^[A-Za-z0-9._-]{1,100}$").matches(repo)) { "bad repo name" }
        require(repo != "." && repo != ".." && !repo.contains("..")) { "bad repo name" }
        return "$base/repos/$owner/$repo"
    }

    private fun call(method: String, url: String, body: String? = null, allowRedirect: Boolean = false): HttpResult {
        val t = token()?.takeIf { it.isNotBlank() } ?: throw GitHubError(401, "No GitHub token saved on this device")
        val r = http.request(method, url, mapOf(
            "Authorization" to "Bearer $t", "Accept" to "application/vnd.github+json",
            "X-GitHub-Api-Version" to "2022-11-28", "User-Agent" to "CyberOS-app"
        ), body)
        if (r.code !in 200..299 && !(allowRedirect && r.code == 302)) throw GitHubError(r.code, "GitHub ${r.code} for $method ${url.removePrefix(base)}")
        if (r.body.size > MAX_API_BYTES && !allowRedirect) throw GitHubError(413, "response too large")
        return r
    }

    fun listWorkflows(repo: String): List<Workflow> {
        val a = JSONObject(String(call("GET", "${repoPath(repo)}/actions/workflows?per_page=100").body)).optJSONArray("workflows") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optString("state") == "active" }
            .map { Workflow(it.optLong("id"), it.optString("name"), it.optString("path")) }
    }

    /** workflow_dispatch: the workflow file must declare `on: workflow_dispatch`. Returns on 204. */
    fun dispatch(repo: String, workflowId: Long, ref: String, inputs: Map<String, String> = emptyMap()) {
        require(ref.isNotBlank() && !ref.contains("..")) { "bad ref" }
        val body = JSONObject().put("ref", ref).put("inputs", JSONObject(inputs as Map<*, *>)).toString()
        call("POST", "${repoPath(repo)}/actions/workflows/$workflowId/dispatches", body)
    }

    fun listRuns(repo: String, limit: Int = 20): List<Run> {
        val a = JSONObject(String(call("GET", "${repoPath(repo)}/actions/runs?per_page=${limit.coerceIn(1, 50)}").body)).optJSONArray("workflow_runs") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            Run(it.optLong("id"), it.optString("name"), it.optString("status"), it.optString("conclusion"), it.optString("head_branch"), it.optString("html_url"))
        }
    }

    fun listArtifacts(repo: String, runId: Long): List<ArtifactRef> {
        val a = JSONObject(String(call("GET", "${repoPath(repo)}/actions/runs/$runId/artifacts").body)).optJSONArray("artifacts") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            ArtifactRef(it.optLong("id"), it.optString("name"), it.optLong("size_in_bytes"), it.optBoolean("expired"))
        }
    }

    /** Artifacts over 25 MB are refused: this runs on a phone and the triage only needs small result files. */
    fun downloadArtifact(repo: String, a: ArtifactRef): ByteArray {
        if (a.expired) throw GitHubError(410, "artifact expired")
        if (a.sizeBytes > MAX_ARTIFACT_BYTES) throw GitHubError(413, "artifact too large for on-device triage")
        val first = call("GET", "${repoPath(repo)}/actions/artifacts/${a.id}/zip", allowRedirect = true)
        if (first.code != 302) {
            if (first.body.size > MAX_ARTIFACT_BYTES) throw GitHubError(413, "artifact too large for on-device triage")
            return first.body
        }
        // The signed blob URL is on another host: fetch it WITHOUT the GitHub token.
        val loc = first.location ?: throw GitHubError(502, "redirect without location")
        if (!loc.startsWith("https://")) throw GitHubError(502, "refusing non-https redirect")
        val second = http.request("GET", loc, mapOf("User-Agent" to "CyberOS-app"), null)
        if (second.code !in 200..299) throw GitHubError(second.code, "artifact blob ${second.code}")
        // The blob host can lie about size: enforce the cap on actual bytes.
        if (second.body.size > MAX_ARTIFACT_BYTES) throw GitHubError(413, "artifact too large for on-device triage")
        return second.body
    }

    fun createIssue(repo: String, title: String, body: String): String {
        val r = call("POST", "${repoPath(repo)}/issues", JSONObject().put("title", title).put("body", body).toString())
        return JSONObject(String(r.body)).optString("html_url")
    }

    /** Opens a DRAFT PR from an existing branch. It never merges. */
    fun openDraftPr(repo: String, title: String, head: String, base: String, body: String): String {
        val r = call("POST", "${repoPath(repo)}/pulls", JSONObject().put("title", title).put("head", head).put("base", base).put("body", body).put("draft", true).toString())
        return JSONObject(String(r.body)).optString("html_url")
    }
}
