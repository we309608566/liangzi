package com.mir2.preview

import java.io.File
import java.util.Locale

/** Finds optional server DB tables without making any one server version a startup dependency. */
object OptionalDbDiscovery {
    private val targetNames = setOf("monster.db", "magic.db")

    fun discover(clientRoot: File, maxServerDepth: Int = 8): List<File> {
        val data = File(clientRoot, "Data")
        val server = File(clientRoot, "Server")
        val found = ArrayList<File>()

        data.listFiles()?.filterTo(found) {
            it.isFile && it.name.lowercase(Locale.ROOT) in targetNames
        }

        if (server.isDirectory) {
            server.walkTopDown()
                .maxDepth(maxServerDepth.coerceAtLeast(1))
                .filter { it.isFile && it.name.lowercase(Locale.ROOT) in targetNames }
                .forEach(found::add)
        }

        return found.distinctBy {
            try { it.canonicalPath } catch (_: Exception) { it.absolutePath }
        }.sortedBy {
            try { it.relativeTo(clientRoot).invariantSeparatorsPath.lowercase(Locale.ROOT) }
            catch (_: Exception) { it.absolutePath.lowercase(Locale.ROOT) }
        }
    }

    /**
     * Prefer the unique versioned Server Monster.DB over a Data copy.
     * Multiple server-version candidates remain ambiguous and are never guessed.
     * If no Server candidate exists, fall back to a Data-root Monster.DB or a
     * single remaining candidate.
     */
    fun selectMonsterTable(clientRoot: File, candidates: List<File>): File? {
        val monsters = candidates.filter { it.name.equals("Monster.DB", ignoreCase = true) }
        if (monsters.isEmpty()) return null

        val serverDirectory = File(clientRoot, "Server")
        val serverPath = try { serverDirectory.canonicalPath } catch (_: Exception) { serverDirectory.absolutePath }
        val serverPrefix = serverPath.trimEnd(File.separatorChar) + File.separator
        val serverMonsters = monsters.filter {
            val path = try { it.canonicalPath } catch (_: Exception) { it.absolutePath }
            path.startsWith(serverPrefix)
        }
        if (serverMonsters.size > 1) return null
        if (serverMonsters.size == 1) return serverMonsters.single()

        val dataDirectory = File(clientRoot, "Data")
        val dataDirectoryPath = try { dataDirectory.canonicalPath } catch (_: Exception) { dataDirectory.absolutePath }
        return monsters.firstOrNull {
            val parentPath = try { it.parentFile?.canonicalPath } catch (_: Exception) { it.parentFile?.absolutePath }
            parentPath == dataDirectoryPath
        } ?: monsters.singleOrNull()
    }

}
