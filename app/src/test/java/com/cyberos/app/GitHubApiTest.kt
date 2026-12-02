package com.cyberos.app

import com.cyberos.app.github.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class GitHubApiTest {

    private class Fake(val replies: ArrayDeque<HttpResult>) : HttpTransport {
        val calls = ArrayList<Triple<String, String, Map<String, String>>>()
        val bodies = ArrayList<String?>()
        override fun request(method: String, url: String, headers: Map<String, String>, body: String?): HttpResult {
            calls.add(Triple(method, url, headers)); bodies.add(body); return replies.removeFirst()
        }
    }
    private fun ok(json: String, code: Int = 200) = HttpResult(code, json.toByteArray())
    private fun api(f: Fake, tok: String? = "tkn") = GitHubApi("Tawffik", { tok }, f)

    @Test fun `no token means no request`() {
        val f = Fake(ArrayDeque())
        try { api(f, null).listRuns("x"); fail() } catch (e: GitHubError) { assertEquals(401, e.code) }
        assertTrue(f.calls.isEmpty())
    }

    @Test fun `repo names are validated and the owner is fixed`() {
        val f = Fake(ArrayDeque())
        for (bad in listOf("a/b", "../x", "", "a b", "x?y=1")) {
            try { api(f).listRuns(bad); fail("accepted $bad") } catch (_: IllegalArgumentException) {}
        }
        assertTrue(f.calls.isEmpty())
    }

    @Test fun `dispatch sends ref and inputs to the workflow endpoint`() {
        val f = Fake(ArrayDeque(listOf(HttpResult(204, ByteArray(0)))))
        api(f).dispatch("My-App", 42, "feature/x", mapOf("scan" to "full"))
        assertEquals("POST", f.calls[0].first)
        assertEquals("https://api.github.com/repos/Tawffik/My-App/actions/workflows/42/dispatches", f.calls[0].second)
        assertEquals("Bearer tkn", f.calls[0].third["Authorization"])
        val b = org.json.JSONObject(f.bodies[0]!!)
        assertEquals("feature/x", b.getString("ref")); assertEquals("full", b.getJSONObject("inputs").getString("scan"))
    }

    @Test fun `error status becomes GitHubError without echoing the token`() {
        val f = Fake(ArrayDeque(listOf(ok("{}", 403))))
        try { api(f).listWorkflows("r"); fail() } catch (e: GitHubError) {
            assertEquals(403, e.code); assertFalse(e.message!!.contains("tkn"))
        }
    }

    @Test fun `artifact download follows the redirect without the token`() {
        val f = Fake(ArrayDeque(listOf(HttpResult(302, ByteArray(0), "https://blob.example/a.zip?sig=1"), HttpResult(200, byteArrayOf(1, 2, 3)))))
        val bytes = api(f).downloadArtifact("r", ArtifactRef(7, "a", 10, false))
        assertArrayEquals(byteArrayOf(1, 2, 3), bytes)
        assertEquals("Bearer tkn", f.calls[0].third["Authorization"])
        assertNull("token leaked to blob host", f.calls[1].third["Authorization"])
    }

    @Test fun `non-https redirect, expired and oversized artifacts are refused`() {
        val f = Fake(ArrayDeque(listOf(HttpResult(302, ByteArray(0), "http://evil.example/x"))))
        try { api(f).downloadArtifact("r", ArtifactRef(7, "a", 10, false)); fail() } catch (e: GitHubError) { assertEquals(502, e.code) }
        try { api(f).downloadArtifact("r", ArtifactRef(7, "a", 10, true)); fail() } catch (e: GitHubError) { assertEquals(410, e.code) }
        try { api(f).downloadArtifact("r", ArtifactRef(7, "a", 26L * 1024 * 1024, false)); fail() } catch (e: GitHubError) { assertEquals(413, e.code) }
    }

    @Test fun `pull requests are always opened as drafts`() {
        val f = Fake(ArrayDeque(listOf(ok("""{"html_url":"https://github.com/Tawffik/r/pull/1"}""", 201))))
        api(f).openDraftPr("r", "t", "feature/x", "main", "b")
        assertTrue(org.json.JSONObject(f.bodies[0]!!).getBoolean("draft"))
    }

    @Test fun `client source has no merge, delete or contents-write capability`() {
        val src = File("src/main/java/com/cyberos/app/github/GitHubApi.kt").readText()
        assertFalse(src.contains("/merge")); assertFalse(src.contains("\"PUT\"")); assertFalse(src.contains("\"DELETE\""))
        assertFalse(src.contains("\"PATCH\"")); assertFalse(src.contains("/git/refs")); assertFalse(src.contains("/contents/"))
    }
}
