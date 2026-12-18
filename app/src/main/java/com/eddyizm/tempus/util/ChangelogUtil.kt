package com.eddyizm.tempus.util

import android.content.Context
import com.eddyizm.tempus.R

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
        Regex("""^##\s+\[?([^\]\s]+)\]?(?:\([^)]+\))?\s*(?:\(([^)]+)\)|-\s*(.+))?$""")

    private val prSuffixRegex =
        Regex("""\s+by\s+@[\w-]+\s+in\s+https?://\S+$""")

    private val prefixRegex =
        Regex("""^([a-zA-Z0-9_-]+(?:\([^)]+\))?):\s*(.+)$""")

    enum class GroupKind(val order: Int) {
        FEATURES(0),
        FIXES(1),
        MAINTENANCE(2),
        OTHER(3);

        fun label(context: Context): String = when (this) {
            FEATURES -> context.getString(R.string.la_greeting_changelog_subtitle_features)
            FIXES -> context.getString(R.string.la_greeting_changelog_subtitle_fixes)
            MAINTENANCE -> context.getString(R.string.la_greeting_changelog_subtitle_maintenance)
            OTHER -> context.getString(R.string.la_greeting_changelog_subtitle_others)
        }

        companion object {
            fun fromTag(tag: String?): GroupKind? {
                val baseType = tag?.substringBefore("(")?.lowercase() ?: return null
                return when (baseType) {
                    "feat", "feature", "features", "added" -> FEATURES
                    "fix", "bugfix", "fixes", "fixed" -> FIXES
                    "chore", "perf", "refactor", "build", "ci", "docs", "test", "style",
                    "maintenance", "changed", "removed", "deprecated" -> MAINTENANCE
                    else -> OTHER
                }
            }

            fun fromHeading(heading: String): GroupKind? {
                val normalized = heading.removePrefix("#").trim().lowercase()
                return when {
                    normalized.contains("feature") || normalized.startsWith("feat") || normalized.contains("added") -> FEATURES
                    normalized.contains("fix") || normalized.contains("bug") -> FIXES
                    normalized.contains("maint") || normalized.contains("chore") ||
                            normalized.contains("refactor") || normalized.contains("doc") ||
                            normalized.contains("changed") || normalized.contains("removed") -> MAINTENANCE
                    else -> null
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
        return parse(
            markdown = rawMarkdown,
            currentVersionName = currentVersionName,
            labelResolver = { group -> group.label(context) }
        )
    }

    fun parse(
        markdown: String,
        currentVersionName: String? = null,
        labelResolver: (GroupKind) -> String = { it.name }
    ): List<ChangelogRow> {
        val rows = mutableListOf<ChangelogRow>()
        val normalizedCurrentVersion = currentVersionName?.trim()?.removePrefix("v")?.removePrefix("V")

        var currentVersion: String? = null
        var currentDate = ""
        var currentSectionGroup: GroupKind? = null
        var inNewContributors = false
        val currentEntries = mutableListOf<ParsedEntry>()
        var rowCounter = 0

        fun flushRelease() {
            val version = currentVersion ?: return
            val cleanVersion = version.removePrefix("v").removePrefix("V")

            rows += ChangelogRow.VersionHeader(
                versionName = "v$cleanVersion",
                date = currentDate,
                isNew = normalizedCurrentVersion != null && cleanVersion == normalizedCurrentVersion
            )

            val grouped = currentEntries
                .groupBy { it.group }
                .toSortedMap(compareBy { it.order })

            for ((group, entries) in grouped) {
                rows += ChangelogRow.CategoryHeader(
                    id = "${cleanVersion}_cat_${group.name}_${rowCounter++}",
                    title = labelResolver(group)
                )
                for (entry in entries) {
                    rows += ChangelogRow.ChangeBullet(
                        id = "${cleanVersion}_item_${rowCounter++}",
                        categoryTag = entry.tag,
                        description = entry.description
                    )
                }
            }

            currentEntries.clear()
        }

        for (rawLine in markdown.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("# Changelog", ignoreCase = true)) continue

            if (line.startsWith("## ")) {
                val versionMatch = versionHeaderRegex.matchEntire(line)
                if (versionMatch != null) {
                    val rawVersion = versionMatch.groupValues[1].trim()
                    if (rawVersion.equals("unreleased", ignoreCase = true)) {
                        flushRelease()
                        currentVersion = null
                        continue
                    }

                    flushRelease()
                    currentVersion = rawVersion
                    currentDate = versionMatch.groupValues[2].ifEmpty { versionMatch.groupValues[3] }.trim()
                    currentSectionGroup = null
                    inNewContributors = false
                    continue
                }
            }

            if (line.startsWith("#")) {
                inNewContributors = line.contains("New Contributors", ignoreCase = true)
                if (!inNewContributors) {
                    currentSectionGroup = GroupKind.fromHeading(line)
                }
                continue
            }

            if (inNewContributors || line.startsWith("**Full Changelog**")) {
                continue
            }

            if ((line.startsWith("- ") || line.startsWith("* ")) && currentVersion != null) {
                val cleanedLine = line
                    .drop(2)
                    .replace(prSuffixRegex, "")
                    .trim()

                val match = prefixRegex.matchEntire(cleanedLine)
                val tag = match?.groupValues?.get(1)
                val description = match?.groupValues?.get(2)?.trim() ?: cleanedLine
                val resolvedGroup = GroupKind.fromTag(tag)
                    ?: currentSectionGroup
                    ?: GroupKind.OTHER

                currentEntries += ParsedEntry(
                    group = resolvedGroup,
                    tag = tag,
                    description = description
                )
            }
        }

        flushRelease()
        return rows
    }
}