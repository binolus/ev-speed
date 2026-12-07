package com.evspeed.app.update

object UpdateVersionComparator {

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseParts(remoteTag)
        val currentParts = parseParts(currentVersion)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    internal fun parseParts(rawVersion: String): List<Int> {
        val cleaned = rawVersion.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return emptyList()

        return cleaned.split('.').mapNotNull { part ->
            part.trim().toIntOrNull()
        }
    }
}
