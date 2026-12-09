package com.evspeed.app.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

enum class ChangelogBadgeType {
    NEW,
    FIX,
    IMPROVEMENT
}

data class ChangelogEntry(
    val type: ChangelogBadgeType,
    val title: String,
    val description: String
)

data class ReleaseChangelog(
    val version: String,
    val items: List<ChangelogEntry>
)

object RoadmapChangelogParser {

    private val headerRegex = Regex(
        pattern = "^##\\s+v([^:\\s(]+)(?:\\s*\\(([^)]*)\\))?(?::\\s*(.*))?$",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val boldColonRegex = Regex("^\\*\\*(.+?):\\*\\*\\s*(.*)$")
    private val boldOnlyRegex = Regex("^\\*\\*(.+?)\\*\\*\\s*(.*)$")

    fun parseCompletedReleases(markdown: String): List<ReleaseChangelog> {
        if (markdown.isBlank()) return emptyList()

        val releases = ArrayList<ReleaseChangelog>()
        var currentVersion: String? = null
        var currentItems = ArrayList<ChangelogEntry>()
        var activeTitle: String? = null
        var activeDescParts = ArrayList<String>()

        fun flushEntry() {
            val title = activeTitle ?: return
            val desc = activeDescParts.joinToString("\n").trim()
            if (title.isNotBlank() || desc.isNotBlank()) {
                val badge = classifyBadge(title, desc)
                currentItems.add(
                    ChangelogEntry(
                        type = badge,
                        title = title.ifBlank { "Update" },
                        description = desc
                    )
                )
            }
            activeTitle = null
            activeDescParts = ArrayList()
        }

        fun flushRelease() {
            flushEntry()
            val ver = currentVersion ?: return
            if (currentItems.isNotEmpty()) {
                releases.add(ReleaseChangelog(version = ver, items = currentItems.toList()))
            }
            currentVersion = null
            currentItems = ArrayList()
        }

        for (rawLine in markdown.lines()) {
            val trimmedEnd = rawLine.trimEnd()
            val trimmed = trimmedEnd.trim()

            if (trimmed.startsWith("## ")) {
                flushRelease()
                val match = headerRegex.find(trimmed)
                if (match != null) {
                    val verRaw = match.groupValues[1].trim()
                    val parenStatus = match.groupValues[2].trim()
                    val fullHeader = trimmed.lowercase()
                    val isCompleted = parenStatus.contains("completed", ignoreCase = true) ||
                        fullHeader.contains("(completed")
                    val isPlanned = parenStatus.contains("planned", ignoreCase = true) ||
                        fullHeader.contains("(planned")
                    if (isCompleted && !isPlanned) {
                        currentVersion = verRaw
                    }
                }
                continue
            }

            if (currentVersion == null) continue

            if (rawLine.startsWith("  - ") || rawLine.startsWith("    - ")) {
                val subText = cleanMarkdown(trimmed.removePrefix("- ").trim())
                if (subText.isNotEmpty() && activeTitle != null) {
                    activeDescParts.add("• $subText")
                }
                continue
            }

            if (trimmed.startsWith("- ")) {
                flushEntry()
                val bulletBody = trimmed.removePrefix("- ").trim()
                val boldColon = boldColonRegex.find(bulletBody)
                val boldOnly = if (boldColon == null) boldOnlyRegex.find(bulletBody) else null
                when {
                    boldColon != null -> {
                        activeTitle = cleanMarkdown(boldColon.groupValues[1])
                        val rest = cleanMarkdown(boldColon.groupValues[2])
                        if (rest.isNotEmpty()) activeDescParts.add(rest)
                    }
                    boldOnly != null -> {
                        activeTitle = cleanMarkdown(boldOnly.groupValues[1])
                        val rest = cleanMarkdown(boldOnly.groupValues[2])
                        if (rest.isNotEmpty()) activeDescParts.add(rest)
                    }
                    else -> {
                        val cleaned = cleanMarkdown(bulletBody)
                        activeTitle = cleaned.take(60).let { if (cleaned.length > 60) "$it..." else it }
                        activeDescParts.add(cleaned)
                    }
                }
            }
        }
        flushRelease()
        return releases.reversed()
    }

    private fun cleanMarkdown(raw: String): String {
        return raw.replace("`", "")
            .replace("**", "")
            .trim()
    }

    private fun classifyBadge(title: String, desc: String): ChangelogBadgeType {
        val combined = "$title $desc".lowercase()
        return when {
            combined.contains("fix") ||
                combined.contains("crash") ||
                combined.contains("bug") ||
                combined.contains("verifyerror") ||
                combined.contains("clipping") -> ChangelogBadgeType.FIX
            combined.contains("fallback") ||
                combined.contains("improv") ||
                combined.contains("polish") ||
                combined.contains("upgrade") ||
                combined.contains("bilingual") ||
                combined.contains("sync") -> ChangelogBadgeType.IMPROVEMENT
            else -> ChangelogBadgeType.NEW
        }
    }
}

object OnlineChangelogFetcher {

    private const val PREFS_NAME = "ev_speed_changelog_cache"
    private const val KEY_CACHED_MARKDOWN = "cached_roadmap_md"

    fun loadCached(context: Context): List<ReleaseChangelog> {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = sp.getString(KEY_CACHED_MARKDOWN, null) ?: return emptyList()
        return RoadmapChangelogParser.parseCompletedReleases(cached)
    }

    suspend fun fetchAndCache(context: Context, repo: String): List<ReleaseChangelog> {
        return withContext(Dispatchers.IO) {
            val cleanRepo = repo.trim().trim('/').ifEmpty { "binolus/ev-speed" }
            val rawUrl = "https://raw.githubusercontent.com/$cleanRepo/main/ROADMAP.md"
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("User-Agent", "EVSpeed-Android")
                }
                if (conn.responseCode in 200..299) {
                    val md = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val parsed = RoadmapChangelogParser.parseCompletedReleases(md)
                    if (parsed.isNotEmpty()) {
                        context.applicationContext
                            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .putString(KEY_CACHED_MARKDOWN, md)
                            .apply()
                        return@withContext parsed
                    }
                }
            } catch (_: Exception) {
                // Fall back to cached markdown below
            } finally {
                conn?.disconnect()
            }
            loadCached(context)
        }
    }
}
