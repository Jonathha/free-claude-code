package com.example.fcc.agent

import java.io.File
import java.util.UUID

/**
 * Keep recent compaction backups only. Never prune the live transcript or
 * activity records: both are needed to restore tool history and UI details.
 */
internal fun pruneCompactionArchives(root: File) {
    runCatching {
        val canonicalRoot = root.canonicalFile
        if (canonicalRoot != root.absoluteFile || !root.isDirectory) return
        val archives = root.listFiles().orEmpty().filter { candidate ->
            candidate.isFile && candidate.canonicalFile == candidate.absoluteFile &&
                candidate.name.endsWith(".json") &&
                runCatching {
                    UUID.fromString(candidate.name.removeSuffix(".json")).toString() ==
                        candidate.name.removeSuffix(".json")
                }.getOrDefault(false)
        }.sortedWith(compareByDescending<File> { it.lastModified() }.thenBy { it.name })
        var retainedBytes = 0L
        var retainedCount = 0
        for (archive in archives) {
            val size = archive.length()
            // Retain at least the latest successful backup even if oversized.
            if (retainedCount == 0 || (retainedCount < 12 && size <= 128L * 1024 * 1024 - retainedBytes)) {
                retainedCount++
                retainedBytes += size
            } else {
                archive.delete()
            }
        }
    }
}
