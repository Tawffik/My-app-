package com.cyberos.app.data

import org.w3c.dom.Element
import org.w3c.dom.NodeList
import org.xml.sax.InputSource
import java.io.StringReader
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

object RssAtomParser {

    data class ParsedItem(
        val title: String,
        val link: String,
        val author: String,
        val publishedAt: Long,
        val summary: String
    )

    const val MAX_XML_CHARS = 5_000_000
    const val MAX_ITEMS = 200
    const val MAX_TITLE = 300
    const val MAX_LINK = 2048
    const val MAX_AUTHOR = 140
    const val MAX_SUMMARY = 2000

    fun parse(xml: String): List<ParsedItem> {
        if (xml.length > MAX_XML_CHARS) return emptyList()
        return try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = false
            // Feed XML is remote-untrusted: no DOCTYPE entities (XXE /
            // billion-laughs), no XInclude, no external DTD/schema access.
            // Each feature is set defensively; a parser that rejects one
            // still gets the rest, and the entity resolver below returns
            // empty for anything external that slips through.
            factory.isXIncludeAware = false
            factory.isExpandEntityReferences = false
            for (feature in listOf(
                "http://apache.org/xml/features/disallow-doctype-decl",
                "http://xml.org/sax/features/external-general-entities",
                "http://xml.org/sax/features/external-parameter-entities",
                "http://apache.org/xml/features/nonvalidating/load-external-dtd"
            )) {
                try {
                    factory.setFeature(feature, feature.endsWith("disallow-doctype-decl"))
                } catch (_: Exception) { }
            }
            try { factory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "") } catch (_: Exception) { }
            try { factory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "") } catch (_: Exception) { }
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
            val doc = builder.parse(InputSource(StringReader(xml)))
            doc.documentElement?.normalize()

            val rssItems = doc.getElementsByTagName("item")
            if (rssItems.length > 0) {
                parseRss(rssItems)
            } else {
                val atomEntries = doc.getElementsByTagName("entry")
                parseAtom(atomEntries)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseRss(items: NodeList): List<ParsedItem> {
        val out = mutableListOf<ParsedItem>()
        for (i in 0 until minOf(items.length, MAX_ITEMS)) {
            val el = items.item(i) as? Element ?: continue
            val title = text(el, "title").take(MAX_TITLE)
            val link = text(el, "link").take(MAX_LINK)
            var author = text(el, "author")
            if (author.isBlank()) author = text(el, "dc:creator")
            author = author.take(MAX_AUTHOR)
            val pubDate = text(el, "pubDate")
            val desc = text(el, "description").take(MAX_SUMMARY)
            if (title.isBlank() && link.isBlank()) continue
            out.add(ParsedItem(title, link, author, parseRfc822Date(pubDate), desc))
        }
        return out
    }

    private fun parseAtom(entries: NodeList): List<ParsedItem> {
        val out = mutableListOf<ParsedItem>()
        for (i in 0 until minOf(entries.length, MAX_ITEMS)) {
            val el = entries.item(i) as? Element ?: continue
            val title = text(el, "title").take(MAX_TITLE)
            val link = linkHref(el).take(MAX_LINK)
            val author = text(el, "name").take(MAX_AUTHOR)
            var updated = text(el, "updated")
            if (updated.isBlank()) updated = text(el, "published")
            var summary = text(el, "summary")
            if (summary.isBlank()) summary = text(el, "content")
            summary = summary.take(MAX_SUMMARY)
            if (title.isBlank() && link.isBlank()) continue
            out.add(ParsedItem(title, link, author, parseIsoDate(updated), summary))
        }
        return out
    }

    private fun text(el: Element, tag: String): String {
        val nodes = el.getElementsByTagName(tag)
        if (nodes.length == 0) return ""
        return nodes.item(0)?.textContent?.trim() ?: ""
    }

    private fun linkHref(el: Element): String {
        val nodes = el.getElementsByTagName("link")
        for (i in 0 until nodes.length) {
            val n = nodes.item(i) as? Element ?: continue
            val href = n.getAttribute("href")
            if (href.isNotBlank()) return href
        }
        return text(el, "link")
    }

    private fun parseRfc822Date(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf("EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz")
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US)
                val parsed = sdf.parse(raw)
                if (parsed != null) return parsed.time
            } catch (_: Exception) { }
        }
        return 0L
    }

    private fun parseIsoDate(raw: String): Long {
        if (raw.isBlank()) return 0L
        return try { Instant.parse(raw).toEpochMilli() } catch (_: Exception) { 0L }
    }
}
