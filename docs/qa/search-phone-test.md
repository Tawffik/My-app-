# Redmi 9C check: offline search (needs an APK that includes feature/search-ui)
1. Install the APK (allow install from the file manager once).
2. Open the app, create two notes: "IDOR basics" tagged idor, "XSS notes" tagged xss.
3. Turn on airplane mode.
4. Open Search. Expect: recent notes listed.
5. Type "idor". Expect: "IDOR basics" appears within about half a second.
6. Type "zzzz". Expect: No results for "zzzz".
7. Clear the box. Expect: recent notes again.
8. Type "tag:xss". Expect: only "XSS notes".
9. Edit "IDOR basics" title to "Authz basics", search "idor" again. Expect: no result for the title (tag still matches if kept).
10. Screenshot steps 5, 6, 8. Send them.
