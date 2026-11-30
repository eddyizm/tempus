package com.eddyizm.tempus.ui.changelog

import android.content.Context
import com.eddyizm.tempus.R
import kotlin.collections.iterator

sealed interface ChangelogRow {
    data class VersionHeader(
        val versionName: String,
        val date: String,
        val isNew: Boolean
    ) : ChangelogRow

    data class CategoryHeader(
        val id: String,
        val title: String
    ) : ChangelogRow

    data class ChangeBullet(
        val id: String,
        val categoryTag: String?,
        val description: String
    ) : ChangelogRow
}

object ChangelogParser {

    private val versionHeaderRegex =
        Regex("""^##\s+\[([^\]]+)\](?:\([^)]+\))?\s*(?:\(([^)]+)\)|-\s*(.+))?$""")

    private val prSuffixRegex =
        Regex("""\s+by\s+@[\w-]+\s+in\s+https?://\S+$""")

    // Matches conventional prefixes like "feat:", "fix:", "chore(i18n):", "docs:"
    private val prefixRegex =
        Regex("""^([a-zA-Z0-9_-]+(?:\([^)]+\))?):\s*(.+)$""")

    private enum class GroupKind(val order: Int, val label: String) {
        FEATURES(0, R.string.la_greeting_changelog_subtitle_features.toString()),
        FIXES(1, R.string.la_greeting_changelog_subtitle_fixes.toString()),
        MAINTENANCE(2, R.string.la_greeting_changelog_subtitle_maintenance.toString()),
        OTHER(3, R.string.la_greeting_changelog_subtitle_others.toString());

        companion object {
            fun fromTag(tag: String?): GroupKind {
                val baseType = tag?.substringBefore("(")?.lowercase()
                return when (baseType) {
                    "feat", "feature" -> FEATURES
                    "fix", "bugfix" -> FIXES
                    "chore", "perf", "refactor", "build", "ci", "docs", "test", "style" -> MAINTENANCE
                    else -> OTHER
                }
            }
        }
    }

    private data class ParsedEntry(
        val group: GroupKind,
        val tag: String?,
        val description: String
    )

    fun loadFromAssets(
        context: Context,
        fileName: String = "CHANGELOG.md",
        currentVersionName: String? = null
    ): List<ChangelogRow> {
        val rawMarkdown = context.assets.open(fileName).bufferedReader().use { it.readText() }
        return parse(rawMarkdown, currentVersionName)
    }

    fun parse(markdown: String, currentVersionName: String? = null): List<ChangelogRow> {
        val rows = mutableListOf<ChangelogRow>()

        var currentVersion: String? = null
        var currentDate: String = ""
        var inNewContributors = false
        val currentEntries = mutableListOf<ParsedEntry>()
        var rowCounter = 0

        fun flushRelease() {
            val version = currentVersion ?: return
            rows += ChangelogRow.VersionHeader(
                versionName = "v$version",
                date = currentDate,
                isNew = currentVersionName != null && version == currentVersionName
            )

            val grouped = currentEntries
                .groupBy { it.group }
                .toSortedMap(compareBy { it.order })

            for ((group, entries) in grouped) {
                rows += ChangelogRow.CategoryHeader(
                    id = "${version}_cat_${group.name}_${rowCounter++}",
                    title = group.label
                )
                for (entry in entries) {
                    rows += ChangelogRow.ChangeBullet(
                        id = "${version}_item_${rowCounter++}",
                        categoryTag = entry.tag,
                        description = entry.description
                    )
                }
            }

            currentEntries.clear()
        }

        for (rawLine in markdown.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line == "# Changelog") continue

            // 1. Version heading: ## [4.33.0](...) (2026-11-26)
            val versionMatch = versionHeaderRegex.matchEntire(line)
            if (versionMatch != null) {
                flushRelease()
                currentVersion = versionMatch.groupValues[1]
                currentDate = versionMatch.groupValues[2].ifEmpty { versionMatch.groupValues[3] }
                inNewContributors = false
                continue
            }

            // 2. Sub-headings inside a release (## What's Changed, ### Features, ## New Contributors, etc.)
            if (line.startsWith("#")) {
                inNewContributors = line.contains("New Contributors", ignoreCase = true)
                continue
            }

            // 3. Skip contributor list and Full Changelog footer
            if (inNewContributors || line.startsWith("**Full Changelog**")) {
                continue
            }

            // 4. Match BOTH "- " and "* " bullets (after .trim(), indented bullets also start with "- " or "* ")
            if ((line.startsWith("- ") || line.startsWith("* ")) && currentVersion != null) {
                val cleanedLine = line
                    .drop(2) // removes "- " or "* "
                    .replace(prSuffixRegex, "")
                    .trim()

                val match = prefixRegex.matchEntire(cleanedLine)
                val tag = match?.groupValues?.get(1)
                val description = match?.groupValues?.get(2)?.trim() ?: cleanedLine

                currentEntries += ParsedEntry(
                    group = GroupKind.fromTag(tag),
                    tag = tag,
                    description = description
                )
            }
        }

        flushRelease()
        return rows
    }
}