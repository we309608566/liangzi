package com.mir2.preview

import java.io.File

/** Finds optional server DB tables without making any one server version a startup dependency. */
object OptionalDbDiscovery {
    private val targetNames = setOf("monster.db", "magic.db")

    fun discover(clientRoot: File, maxServerDepth: Int = 8): List<File> {
        val data = File(clientRoot, "Data")
        val server = File(clientRoot, "Server")
        val found = ArrayList<File>()

        data.listFiles()?.filterTo(found) {
            it.isFile && it.name.lowercase() in targetNames
        }

        if (server.isDirectory) {
            server.walkTopDown()
                .maxDepth(maxServerDepth.coerceAtLeast(1))
                .filter { it.isFile && it.name.lowercase() in targetNames }
                .forEach(found::add)
        }

        return found.distinctBy {
            try { it.canonicalPath } catch (_: Exception) { it.absolutePath }
        }.sortedBy {
            try { it.relativeTo(clientRoot).invariantSeparatorsPath.lowercase() }
            catch (_: Exception) { it.absolutePath.lowercase() }
        }
    }

    /**
     * Prefer a unique server-version Monster.DB over a Data copy. Multiple server
     * candidates are ambiguous and are not guessed; use the Data copy only when no
     * server candidate exists.
     */
    fun selectMonsterTable(clientRoot: File, candidates: List<File>): File? {
        val monsters = candidates.filter { it.name.equals("Monster.DB", ignoreCase = true) }
        if (monsters.isEmpty()) return null
        val dataDirectory = File(clientRoot, "Data")
        val dataDirectoryPath = try { dataDirectory.canonicalPath } catch (_: Exception) { dataDirectory.absolutePath }
        val serverCandidates = monsters.filter {
            val parentPath = try { it.parentFile?.canonicalPath } catch (_: Exception) { it.parentFile?.absolutePath }
            parentPath != dataDirectoryPath
        }
        return when {
            serverCandidates.size == 1 -> serverCandidates.single()
            serverCandidates.size > 1 -> null
            else -> monsters.singleOrNull()
        }
    }
}
