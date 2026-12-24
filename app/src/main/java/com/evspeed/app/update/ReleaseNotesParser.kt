package com.evspeed.app.update

enum class ReleaseBlockType {
    HEADING,
    BULLET,
    SUB_BULLET,
    PARAGRAPH
}

data class ReleaseBlock(
    val type: ReleaseBlockType,
    val text: String
)

enum class InlineSegmentType {
    PLAIN,
    BOLD,
    CODE
}

data class InlineSegment(
    val type: InlineSegmentType,
    val text: String
)

object ReleaseNotesParser {

    private val headingRegex = Regex("^#{1,4}\\s+(.+)$")
    private val inlineRegex = Regex("\\*\\*(.+?)\\*\\*|`([^`]+?)`")

    fun parse(rawMarkdown: String, hideTechnicalSections: Boolean = true): List<ReleaseBlock> {
        val blocks = ArrayList<ReleaseBlock>()
        val lines = rawMarkdown.replace("\r\n", "\n").split('\n')
        var skippingTechnical = false

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed == "---" || trimmed == "***") {
                continue
            }

            val headingMatch = headingRegex.find(trimmed)
            if (headingMatch != null) {
                val title = headingMatch.groupValues[1].trim()
                val lower = title.lowercase()
                if (hideTechnicalSections && isTechnicalHeading(lower)) {
                    skippingTechnical = true
                    continue
                }
                skippingTechnical = false
                blocks.add(ReleaseBlock(ReleaseBlockType.HEADING, title))
                continue
            }

            if (skippingTechnical) continue

            val isSubBullet = rawLine.startsWith("  -") || rawLine.startsWith("  *") ||
                rawLine.startsWith("    -") || rawLine.startsWith("    *") || rawLine.startsWith("\t-")
            if (isSubBullet) {
                val content = trimmed.removePrefix("-").removePrefix("*").trim()
                if (content.isNotEmpty()) {
                    blocks.add(ReleaseBlock(ReleaseBlockType.SUB_BULLET, content))
                }
                continue
            }

            if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                val content = trimmed.substring(2).trim()
                if (content.isNotEmpty()) {
                    blocks.add(ReleaseBlock(ReleaseBlockType.BULLET, content))
                }
                continue
            }

            blocks.add(ReleaseBlock(ReleaseBlockType.PARAGRAPH, trimmed))
        }
        return blocks
    }

    fun parseInline(text: String): List<InlineSegment> {
        val segments = ArrayList<InlineSegment>()
        var cursor = 0
        for (match in inlineRegex.findAll(text)) {
            if (match.range.first > cursor) {
                segments.add(
                    InlineSegment(
                        InlineSegmentType.PLAIN,
                        text.substring(cursor, match.range.first)
                    )
                )
            }
            val bold = match.groupValues[1]
            val code = match.groupValues[2]
            if (bold.isNotEmpty()) {
                segments.add(InlineSegment(InlineSegmentType.BOLD, bold))
            } else if (code.isNotEmpty()) {
                segments.add(InlineSegment(InlineSegmentType.CODE, code))
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            segments.add(InlineSegment(InlineSegmentType.PLAIN, text.substring(cursor)))
        }
        if (segments.isEmpty()) {
            segments.add(InlineSegment(InlineSegmentType.PLAIN, text))
        }
        return segments
    }

    private fun isTechnicalHeading(lowerTitle: String): Boolean {
        return lowerTitle.contains("verification") ||
            lowerTitle.contains("verifikasi") ||
            lowerTitle.contains("sha-256") ||
            lowerTitle.contains("sha256") ||
            lowerTitle.contains("checksum") ||
            lowerTitle.contains("download apk") ||
            lowerTitle.contains("unduhan apk")
    }
}
