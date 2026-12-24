package com.evspeed.app.navigation

import java.util.Locale

data class ParsedNavigationPayload(
    val direction: ManeuverDirection,
    val distanceText: String,
    val instruction: String,
    val etaText: String,
    val remainingText: String
)

object GoogleMapsNotificationParser {

    private val distanceRegex = Regex(
        pattern = "^\\s*(?:in|dalam|setelah)?\\s*(\\d+(?:[.,]\\d+)?\\s*(?:m|km|ft|mi|yd))\\b(?:\\s*[·•|\\-–:]\\s*|\\s+)?(.*)$",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val etaPhraseRegex = Regex(
        pattern = "(?:arrive|tiba|eta)\\s*(?:at|pukul|jam)?\\s*(\\d{1,2}[:.]\\d{2})",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val distanceAnyRegex = Regex(
        pattern = "\\b(\\d+(?:[.,]\\d+)?\\s*(?:m|km|ft|mi|yd))\\b",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val etaColonRegex = Regex(
        pattern = "\\b(\\d{1,2}:\\d{2})\\b"
    )

    private val etaDotRegex = Regex(
        pattern = "\\b(\\d{1,2}\\.\\d{2})\\b(?!\\s*(?:km|m|mi|ft|yd|min|mnt|menit|hr|jam)\\b)",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val remainingRegex = Regex(
        pattern = "(\\d+\\s*(?:min|mnt|menit|hr|jam)\\b|\\d+(?:[.,]\\d+)?\\s*(?:km|mi|m)\\b)",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    fun parse(
        title: String,
        text: String,
        subText: String = "",
        bigText: String = ""
    ): ParsedNavigationPayload? {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        val cleanBig = bigText.trim()
        val cleanSub = subText.trim()

        if (cleanTitle.isEmpty() && cleanText.isEmpty() && cleanBig.isEmpty()) {
            return null
        }

        val combinedBody = listOf(cleanTitle, cleanText, cleanBig).firstOrNull { it.isNotEmpty() } ?: ""
        var distanceText = ""
        var instruction = combinedBody

        val leadMatch = distanceRegex.find(cleanTitle)
        if (leadMatch != null) {
            distanceText = leadMatch.groupValues[1].trim()
            val rest = leadMatch.groupValues[2].trim()
            instruction = when {
                rest.isNotEmpty() -> rest
                cleanText.isNotEmpty() -> cleanText
                else -> cleanBig
            }
        } else {
            val inlineMatch = distanceAnyRegex.find(cleanTitle)
            if (inlineMatch != null) {
                distanceText = inlineMatch.groupValues[1].trim()
                instruction = if (cleanText.isNotEmpty()) cleanText else cleanTitle
            } else {
                val textMatch = distanceRegex.find(cleanText)
                if (textMatch != null) {
                    distanceText = textMatch.groupValues[1].trim()
                    instruction = cleanTitle.ifEmpty { textMatch.groupValues[2].trim() }
                } else {
                    val textAnyMatch = distanceAnyRegex.find(cleanText)
                        ?: distanceAnyRegex.find(cleanBig)
                    if (textAnyMatch != null) {
                        distanceText = textAnyMatch.groupValues[1].trim()
                        instruction = cleanTitle.ifEmpty { cleanText }
                    }
                }
            }
        }

        val metadataPool = listOf(cleanSub, cleanText, cleanBig)
            .filter { it.isNotEmpty() }
            .joinToString(" | ")

        val etaText = extractValidEta(metadataPool)

        val remCandidates = remainingRegex.findAll(metadataPool)
            .map { it.groupValues[1].trim() }
            .filter { !it.equals(distanceText, ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .toList()
        val remainingText = remCandidates.take(2).joinToString(" | ")

        val cleanInstruction = instruction.trim().ifEmpty { cleanTitle }
        val fromInstruction = inferDirection(cleanInstruction)
        val direction = if (fromInstruction != ManeuverDirection.STRAIGHT) {
            fromInstruction
        } else {
            val poolDir = inferDirection(listOf(cleanInstruction, cleanTitle, cleanText, cleanBig).joinToString(" "))
            if (poolDir == ManeuverDirection.ARRIVE) ManeuverDirection.STRAIGHT else poolDir
        }

        return ParsedNavigationPayload(
            direction = direction,
            distanceText = distanceText,
            instruction = cleanInstruction,
            etaText = etaText,
            remainingText = remainingText
        )
    }

    private fun extractValidEta(pool: String): String {
        val candidates = sequence {
            etaPhraseRegex.findAll(pool).forEach { yield(it.groupValues[1]) }
            etaColonRegex.findAll(pool).forEach { yield(it.groupValues[1]) }
            etaDotRegex.findAll(pool).forEach { yield(it.groupValues[1]) }
        }
        for (raw in candidates) {
            val normalized = raw.replace('.', ':')
            val parts = normalized.split(':')
            val hour = parts.getOrNull(0)?.toIntOrNull() ?: continue
            val minute = parts.getOrNull(1)?.toIntOrNull() ?: continue
            if (hour in 0..23 && minute in 0..59) {
                return normalized
            }
        }
        return ""
    }

    fun inferDirection(rawText: String): ManeuverDirection {
        val lower = etaPhraseRegex.replace(rawText, "").lowercase(Locale.ROOT)
        return when {
            lower.contains("putar balik") || lower.contains("u-turn") || lower.contains("u turn") ->
                ManeuverDirection.UTURN
            lower.contains("bundaran") || lower.contains("roundabout") || lower.contains("rotary") ->
                ManeuverDirection.ROUNDABOUT
            lower.contains("belok tajam kiri") || lower.contains("belok tajam ke kiri") || lower.contains("tajam ke kiri") || lower.contains("sharp left") ->
                ManeuverDirection.SHARP_LEFT
            lower.contains("belok tajam kanan") || lower.contains("belok tajam ke kanan") || lower.contains("tajam ke kanan") || lower.contains("sharp right") ->
                ManeuverDirection.SHARP_RIGHT
            lower.contains("agak ke kiri") || lower.contains("agak kiri") || lower.contains("slight left") || lower.contains("keep left") || lower.contains("tetap di kiri") ->
                ManeuverDirection.SLIGHT_LEFT
            lower.contains("agak ke kanan") || lower.contains("agak kanan") || lower.contains("slight right") || lower.contains("keep right") || lower.contains("tetap di kanan") ->
                ManeuverDirection.SLIGHT_RIGHT
            lower.contains("belok kiri") || lower.contains("turn left") || lower.contains("ke kiri") || lower.endsWith(" left") ->
                ManeuverDirection.LEFT
            lower.contains("belok kanan") || lower.contains("turn right") || lower.contains("ke kanan") || lower.endsWith(" right") ->
                ManeuverDirection.RIGHT
            lower.contains("tiba") || lower.contains("arrive") || lower.contains("tujuan") || lower.contains("destination") ->
                ManeuverDirection.ARRIVE
            lower.contains("lurus") || lower.contains("continue") || lower.contains("straight") || lower.contains("head ") || lower.contains("menuju") ->
                ManeuverDirection.STRAIGHT
            else -> ManeuverDirection.STRAIGHT
        }
    }
}
