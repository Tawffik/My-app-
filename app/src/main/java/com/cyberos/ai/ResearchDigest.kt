package com.cyberos.ai

object ResearchDigest {

    private val NL = Char(10).toString()

    fun buildDaily(items: List<Pair<String, AnalysisResult>>, maxItems: Int = 20): String {
        if (items.isEmpty()) {
            return "No research today. Save something from the browser share sheet."
        }
        val sb = StringBuilder()
        sb.append("CYBEROS DAILY DIGEST").append(NL)
        sb.append("====================").append(NL)
        var index = 1
        // Caller order is kept (no reordering); only the length is capped.
        val shown = if (maxItems >= 0 && items.size > maxItems) items.take(maxItems) else items
        for (entry in shown) {
            val a = entry.second
            sb.append(index).append(". ").append(entry.first).append(NL)
            sb.append("   type: ").append(a.contentType.name)
              .append(" | confidence: ").append(percent(a.confidence)).append(NL)
            if (a.techniques.isNotEmpty()) {
                sb.append("   techniques: ").append(a.techniques.joinToString(", ")).append(NL)
            }
            index++
        }
        if (shown.size < items.size) sb.append("...and ").append(items.size - shown.size).append(" more").append(NL)
        return sb.toString()
    }

    private fun percent(v: Double): String = ((v * 100).toInt()).toString() + "%"
}
